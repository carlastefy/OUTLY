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
            if (!action.equals("seed") && !action.equals("seed-upgrade")) { throw new IllegalArgumentException("Unknown action"); }
            sql.execute("USE outly_demo");
            db.setAutoCommit(false);
            try {
                try (ResultSet rs = sql.executeQuery("SELECT COUNT(*) FROM utenteregistrato WHERE email='cliente.demo@example.invalid'")) {
                    rs.next();
                    if (rs.getInt(1) > 0) {
                        if (action.equals("seed-upgrade")) {
                            upgradeFixtures(db);
                            db.commit();
                        } else { System.out.println("Synthetic demo already seeded; existing data unchanged."); }
                        return;
                    }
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
                update(db, "INSERT INTO attivita(id_attivita,id_organizzatore,titolo,foto,descrizione,data,ora,indirizzo,citta,provincia,costo,durata,preferenze_socialita,tipologia_attivita,difficolta_tecnica,difficolta_fisica,numero_massimo_partecipanti,caratteristiche_accessibilita) VALUES(900001,900002,'Laboratorio teatrale demo','demo-local','Laboratorio teatrale sintetico per la dimostrazione locale',?,'15:00:00','Via Demo 10','Salerno','SA',20,90,'MEDIA','Arte','NESSUNA','NESSUNA',10,JSON_ARRAY('Sedia a rotelle'))", LocalDate.now().plusDays(7));
                update(db, "INSERT INTO gruppotemporaneo(id_attivita,stato) VALUES(900001,'APERTO')");
                addReviewFixtures(db, hash);
                db.commit();
                System.out.println("Seeded synthetic local demo: cliente.demo@example.invalid / OutlyDemo1! (public demo credentials, not a secret).");
            } catch (Exception failure) { db.rollback(); throw failure; }
        } catch (SQLException failure) {
            // No JDBC messages, SQL statements, passwords or bodies in console output.
            System.err.println("Local database failure: SQLState=" + failure.getSQLState() + " vendor=" + failure.getErrorCode());
            System.exit(1);
        }
    }
    static void upgradeFixtures(Connection db) throws Exception {
        try (Statement query = db.createStatement(); ResultSet rs = query.executeQuery(
                "SELECT titolo,descrizione FROM attivita WHERE id_attivita=900001")) {
            if (rs.next() && "Laboratorio teatrale demo".equals(rs.getString(1))
                    && "Laboratorio teatrale sintetico per la dimostrazione locale".equals(rs.getString(2))) {
                System.out.println("Review fixtures already present; existing data unchanged.");
                return;
            }
        }
        // Upgrade only the original, exact synthetic fixture, never an edited/user-created activity.
        try (Statement query = db.createStatement(); ResultSet rs = query.executeQuery(
                "SELECT COUNT(*) FROM attivita WHERE id_attivita=900001 AND id_organizzatore=900002 AND titolo='Laboratorio creativo demo' AND foto='demo-local' AND descrizione='Attivita sintetica per la dimostrazione locale' AND ora='15:00:00' AND indirizzo='Via Demo 10' AND citta='Salerno' AND provincia='SA' AND costo=20 AND durata=90 AND preferenze_socialita='MEDIA' AND tipologia_attivita='Cultura' AND difficolta_tecnica='NESSUNA' AND difficolta_fisica='NESSUNA' AND numero_massimo_partecipanti=10 AND JSON_LENGTH(caratteristiche_accessibilita)=0 AND stato='PUBBLICATA'")) {
            rs.next();
            if (rs.getInt(1) != 1) { throw new IllegalStateException("Legacy fixture mismatch; no data changed. Review manually."); }
        }
        try (Statement query = db.createStatement(); ResultSet rs = query.executeQuery(
                "SELECT COUNT(*) FROM utenteregistrato WHERE (id_utente=900001 AND email='cliente.demo@example.invalid' AND nome='Demo' AND cognome='cliente') OR (id_utente=900002 AND email='organizzatore.demo@example.invalid' AND nome='Demo' AND cognome='organizzatore') OR (id_utente=900003 AND email='admin.demo@example.invalid' AND nome='Demo' AND cognome='admin')")) {
            rs.next();
            if (rs.getInt(1) != 3) { throw new IllegalStateException("Synthetic owners mismatch; no data changed."); }
        }
        update(db, "UPDATE attivita SET titolo='Laboratorio teatrale demo',descrizione='Laboratorio teatrale sintetico per la dimostrazione locale',tipologia_attivita='Arte',caratteristiche_accessibilita=JSON_ARRAY('Sedia a rotelle') WHERE id_attivita=900001");
        // Preserve the existing date, bookings and group; only newly inserted activities get future dates.
        addReviewFixtures(db, new PasswordService().codifica("OutlyDemo1!".toCharArray()));
        System.out.println("Explicit synthetic-fixture upgrade applied; existing date and bookings retained.");
    }

    static void addReviewFixtures(Connection db, String hash) throws SQLException {
        update(db, "INSERT INTO identitautente(id_utente) VALUES(900004)");
        update(db, "INSERT INTO utenteregistrato(id_utente,email,nome,cognome,password,numero_telefono) VALUES(900004,'partecipante.demo@example.invalid','Demo','partecipante',?,'+390****0001')", hash);
        update(db, "INSERT INTO cliente(id_utente,interessi,preferenze_socialita) VALUES(900004,JSON_ARRAY(),'MEDIA')");
        update(db, "INSERT INTO identitaattivita(id_attivita) VALUES(900002),(900003)");
        update(db, "INSERT INTO attivita(id_attivita,id_organizzatore,titolo,foto,descrizione,data,ora,indirizzo,citta,provincia,costo,durata,preferenze_socialita,tipologia_attivita,difficolta_tecnica,difficolta_fisica,numero_massimo_partecipanti) VALUES(900002,900002,'Trekking demo sul sentiero','demo-local','Escursione sintetica per la dimostrazione locale',?,'09:00:00','Via Demo 20',?,'SA',10,120,'ALTA','Natura','MEDIA','ALTA',15),(900003,900002,'Ceramica demo in atelier','demo-local','Atelier sintetico per la dimostrazione locale',?,'10:00:00','Via Demo 30','Vietri sul Mare','SA',25,120,'BASSA','Arte','BASSA','NESSUNA',8)", LocalDate.now().plusDays(8), "Cava de' Tirreni", LocalDate.now().plusDays(9));
        update(db, "INSERT INTO gruppotemporaneo(id_attivita,stato) VALUES(900002,'APERTO'),(900003,'APERTO')");
        update(db, "INSERT INTO prenotazione(id_attivita,id_cliente,stato) VALUES(900001,900004,'CONFERMATA')");
        try (PreparedStatement query = db.prepareStatement("INSERT INTO clientegruppo(id_cliente,id_gruppo_temporaneo) SELECT 900004,id_gruppo_temporaneo FROM gruppotemporaneo WHERE id_attivita=900001 AND stato='APERTO'")) {
            if (query.executeUpdate() != 1) {
                throw new IllegalStateException("Synthetic activity requires one open group; transaction rolled back.");
            }
        }
    }

    static void update(Connection db, String sql, Object... values) throws SQLException {
        try (PreparedStatement query = db.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) { query.setObject(i + 1, values[i]); }
            query.executeUpdate();
        }
    }
}
