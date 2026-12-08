import it.unisa.outly.application.PasswordService;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Properties;

/** Local demo tooling, not an application endpoint. Never connects to a remote host. */
class Database {
    private static final String URL = "jdbc:mysql://127.0.0.1:3307/?sslMode=DISABLED&allowPublicKeyRetrieval=true&connectTimeout=5000&socketTimeout=10000";
    static Properties load(Path file) throws Exception {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) { properties.load(input); }
        return properties;
    }
    public static void main(String[] args) throws Exception {
        String action = args[0];
        Path state = Path.of(args[1]);
        String admin = load(state.resolve("admin.properties")).getProperty("password");
        Properties config = load(state.resolve("backend.properties"));
        String password = config.getProperty("spring.datasource.password");
        Connection connection;
        try { connection = DriverManager.getConnection(URL, "root", admin); }
        catch (SQLException failure) {
            if (!action.equals("init") || Files.exists(state.resolve("initialized")) || !"28000".equals(failure.getSQLState())) { throw failure; }
            // Only a freshly initialized, explicitly owned local datadir may have a blank root password.
            connection = DriverManager.getConnection(URL, "root", "");
        }
        try (Connection db = connection; Statement sql = db.createStatement()) {
            if (action.equals("shutdown")) { sql.execute("SHUTDOWN"); return; }
            if (action.equals("init")) {
                sql.execute("CREATE DATABASE IF NOT EXISTS outly_demo CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
                sql.execute("USE outly_demo");
                int count;
                try (ResultSet rs = sql.executeQuery("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='outly_demo'")) {
                    rs.next(); count = rs.getInt(1);
                }
                if (count == 0) {
                    String structure = Files.readString(Path.of(args[2])).replaceAll("(?m)^--[^\\r\\n]*", "");
                    for (String part : structure.split(";")) {
                        if (!part.isBlank()) { sql.execute(part); }
                    }
                } else if (count != 12) { throw new IllegalStateException("Partial schema: restore a backup manually; no automatic reset."); }
                // Generated hexadecimal passwords are validated before the account DDL (not bindable in MySQL).
                if (!admin.matches("[a-f0-9]{48}") || !password.matches("[a-f0-9]{48}")) { throw new IllegalStateException("Invalid local credential format"); }
                sql.execute("CREATE USER IF NOT EXISTS 'outly_demo'@'127.0.0.1' IDENTIFIED BY '" + password + "'");
                sql.execute("ALTER USER 'outly_demo'@'127.0.0.1' IDENTIFIED BY '" + password + "'");
                sql.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON outly_demo.* TO 'outly_demo'@'127.0.0.1'");
                sql.execute("ALTER USER 'root'@'localhost' IDENTIFIED BY '" + admin + "'");
                System.out.println("Native local schema ready: 12 tables; application DML account configured.");
                return;
            }
            if (!action.equals("seed")) { throw new IllegalArgumentException("Unknown action"); }
            sql.execute("USE outly_demo");
            db.setAutoCommit(false);
            try {
                try (ResultSet rs = sql.executeQuery("SELECT COUNT(*) FROM utenteregistrato WHERE email='cliente.demo@example.invalid'")) {
                    rs.next();
                    if (rs.getInt(1) > 0) { System.out.println("Synthetic demo already seeded; existing data unchanged."); return; }
                }
                PasswordService service = new PasswordService();
                String hash = service.codifica("OutlyDemo1!".toCharArray());
                if (!service.verifica("OutlyDemo1!".toCharArray(), hash)) { throw new IllegalStateException("Password round trip failed"); }
                for (int id = 900001; id <= 900003; id++) {
                    update(db, "INSERT INTO identitautente(id_utente) VALUES (?)", id);
                    String role = id == 900001 ? "cliente" : id == 900002 ? "organizzatore" : "admin";
                    update(db, "INSERT INTO utenteregistrato(id_utente,email,nome,cognome,password,numero_telefono) VALUES(?,?,?,?,?,?)",
                            id, role + ".demo@example.invalid", "Demo", role, hash, "+390000000000");
                }
                update(db, "INSERT INTO cliente(id_utente,interessi,preferenze_socialita) VALUES(900001,JSON_ARRAY(),'MEDIA'),(900002,JSON_ARRAY(),'MEDIA')");
                update(db, "INSERT INTO amministratore(id_utente) VALUES(900003)");
                update(db, "INSERT INTO richiestaorganizzatore(id_richiesta_organizzatore,id_cliente,nome_esercizio,tipologia_esercizio,indirizzo,partita_iva,descrizione_esercizio,documento,stato,id_amministratore,motivazione_decisione,data_ora_decisione) VALUES(900001,900002,'Laboratorio Demo','Cultura','Via Demo 10','DEMO0000000','Synthetic local demo only','demo-local','APPROVATA',900003,'Synthetic local demo',CURRENT_TIMESTAMP)");
                update(db, "INSERT INTO organizzatore(id_utente,partita_iva,nome_esercizio,tipologia_esercizio,indirizzo_esercizio,descrizione_esercizio,documento_gestione_esercizio,id_richiesta_organizzatore) VALUES(900002,'DEMO0000000','Laboratorio Demo','Cultura','Via Demo 10','Synthetic local demo only','demo-local',900001)");
                update(db, "INSERT INTO identitaattivita(id_attivita) VALUES(900001)");
                update(db, "INSERT INTO attivita(id_attivita,id_organizzatore,titolo,foto,descrizione,data,ora,indirizzo,citta,provincia,costo,durata,preferenze_socialita,tipologia_attivita,difficolta_tecnica,difficolta_fisica,numero_massimo_partecipanti) VALUES(900001,900002,'Laboratorio creativo demo','demo-local','Attivita sintetica per la dimostrazione locale',?,'15:00:00','Via Demo 10','Salerno','SA',20,90,'MEDIA','Cultura','NESSUNA','NESSUNA',10)", LocalDate.now().plusDays(7));
                update(db, "INSERT INTO gruppotemporaneo(id_attivita,stato) VALUES(900001,'APERTO')");
                db.commit();
                System.out.println("Seeded synthetic local demo: cliente.demo@example.invalid / OutlyDemo1! (public demo credentials, not a secret).");
            } catch (Exception failure) { db.rollback(); throw failure; }
        } catch (SQLException failure) {
            // No JDBC messages, SQL statements, passwords or bodies in console output.
            System.err.println("Local database failure: SQLState=" + failure.getSQLState() + " vendor=" + failure.getErrorCode());
            System.exit(1);
        }
    }
    static void update(Connection db, String sql, Object... values) throws SQLException {
        try (PreparedStatement query = db.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) { query.setObject(i + 1, values[i]); }
            query.executeUpdate();
        }
    }
}
