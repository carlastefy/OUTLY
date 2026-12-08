-- Structure-only export; no remote rows were queried.
SET FOREIGN_KEY_CHECKS=0;

CREATE TABLE `amministratore` (
  `id_utente` bigint NOT NULL,
  PRIMARY KEY (`id_utente`),
  CONSTRAINT `fk_amministratore_utente` FOREIGN KEY (`id_utente`) REFERENCES `utenteregistrato` (`id_utente`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `attivita` (
  `id_attivita` bigint NOT NULL,
  `id_organizzatore` bigint NOT NULL,
  `titolo` varchar(50) NOT NULL,
  `foto` varchar(500) NOT NULL,
  `descrizione` varchar(500) NOT NULL,
  `data` date NOT NULL,
  `ora` time(6) NOT NULL,
  `indirizzo` varchar(100) NOT NULL,
  `citta` varchar(50) NOT NULL,
  `provincia` char(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
  `costo` decimal(10,2) NOT NULL DEFAULT '0.00',
  `durata` int NOT NULL,
  `preferenze_socialita` varchar(7) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
  `caratteristiche_accessibilita` json NOT NULL DEFAULT (json_array()),
  `tipologia_attivita` varchar(100) NOT NULL,
  `difficolta_tecnica` varchar(7) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
  `difficolta_fisica` varchar(7) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
  `numero_massimo_partecipanti` int NOT NULL,
  `stato` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL DEFAULT 'PUBBLICATA',
  PRIMARY KEY (`id_attivita`),
  KEY `ix_attivita_organizzatore` (`id_organizzatore`),
  CONSTRAINT `fk_attivita_identita` FOREIGN KEY (`id_attivita`) REFERENCES `identitaattivita` (`id_attivita`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_attivita_organizzatore_storico` FOREIGN KEY (`id_organizzatore`) REFERENCES `identitautente` (`id_utente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_attivita_accessibilita` CHECK (json_schema_valid(_utf8mb4'{"type":"array","items":{"type":"string","minLength":1},"uniqueItems":true}',`caratteristiche_accessibilita`)),
  CONSTRAINT `ck_attivita_capienza` CHECK ((`numero_massimo_partecipanti` between 0 and 99)),
  CONSTRAINT `ck_attivita_citta` CHECK (((char_length(`citta`) between 2 and 50) and (char_length(trim(`citta`)) > 0))),
  CONSTRAINT `ck_attivita_costo` CHECK ((`costo` >= 0)),
  CONSTRAINT `ck_attivita_descrizione` CHECK (((char_length(`descrizione`) between 10 and 500) and (char_length(trim(`descrizione`)) > 0))),
  CONSTRAINT `ck_attivita_difficolta_fisica` CHECK ((`difficolta_fisica` in (_utf8mb4'NESSUNA',_utf8mb4'BASSA',_utf8mb4'MEDIA',_utf8mb4'ALTA'))),
  CONSTRAINT `ck_attivita_difficolta_tecnica` CHECK ((`difficolta_tecnica` in (_utf8mb4'NESSUNA',_utf8mb4'BASSA',_utf8mb4'MEDIA',_utf8mb4'ALTA'))),
  CONSTRAINT `ck_attivita_durata` CHECK ((`durata` > 0)),
  CONSTRAINT `ck_attivita_foto` CHECK ((char_length(trim(`foto`)) > 0)),
  CONSTRAINT `ck_attivita_indirizzo` CHECK (((char_length(`indirizzo`) between 2 and 100) and (char_length(trim(`indirizzo`)) > 0))),
  CONSTRAINT `ck_attivita_ora` CHECK (((`ora` >= _utf8mb4'00:00:00') and (`ora` < _utf8mb4'24:00:00'))),
  CONSTRAINT `ck_attivita_provincia` CHECK (regexp_like(`provincia`,_utf8mb4'^[A-Z]{2}$',_utf8mb4'c')),
  CONSTRAINT `ck_attivita_socialita` CHECK ((`preferenze_socialita` in (_utf8mb4'NESSUNA',_utf8mb4'BASSA',_utf8mb4'MEDIA',_utf8mb4'ALTA'))),
  CONSTRAINT `ck_attivita_stato` CHECK ((`stato` in (_utf8mb4'PUBBLICATA',_utf8mb4'IN_CORSO',_utf8mb4'CONCLUSA',_utf8mb4'ANNULLATA'))),
  CONSTRAINT `ck_attivita_tipologia` CHECK ((char_length(trim(`tipologia_attivita`)) > 0)),
  CONSTRAINT `ck_attivita_titolo` CHECK (((char_length(`titolo`) between 5 and 50) and (char_length(trim(`titolo`)) > 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `cliente` (
  `id_utente` bigint NOT NULL,
  `grado_affidabilita` tinyint NOT NULL DEFAULT '10',
  `interessi` json NOT NULL DEFAULT (json_array()),
  `preferenze_socialita` varchar(7) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin DEFAULT NULL,
  `caratteristiche_accessibilita` json NOT NULL DEFAULT (json_array()),
  PRIMARY KEY (`id_utente`),
  CONSTRAINT `fk_cliente_utente` FOREIGN KEY (`id_utente`) REFERENCES `utenteregistrato` (`id_utente`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `ck_cliente_accessibilita` CHECK (json_schema_valid(_utf8mb4'{"type":"array","items":{"type":"string","minLength":1},"uniqueItems":true}',`caratteristiche_accessibilita`)),
  CONSTRAINT `ck_cliente_affidabilita` CHECK ((`grado_affidabilita` between 0 and 10)),
  CONSTRAINT `ck_cliente_interessi` CHECK (json_schema_valid(_utf8mb4'{"type":"array","items":{"type":"string","minLength":1},"uniqueItems":true}',`interessi`)),
  CONSTRAINT `ck_cliente_socialita` CHECK (((`preferenze_socialita` is null) or (`preferenze_socialita` in (_utf8mb4'NESSUNA',_utf8mb4'BASSA',_utf8mb4'MEDIA',_utf8mb4'ALTA'))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `clientegruppo` (
  `id_cliente` bigint NOT NULL,
  `id_gruppo_temporaneo` bigint NOT NULL,
  PRIMARY KEY (`id_cliente`,`id_gruppo_temporaneo`),
  KEY `ix_clientegruppo_gruppo` (`id_gruppo_temporaneo`),
  CONSTRAINT `fk_clientegruppo_cliente` FOREIGN KEY (`id_cliente`) REFERENCES `cliente` (`id_utente`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_clientegruppo_gruppo` FOREIGN KEY (`id_gruppo_temporaneo`) REFERENCES `gruppotemporaneo` (`id_gruppo_temporaneo`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `gruppotemporaneo` (
  `id_gruppo_temporaneo` bigint NOT NULL AUTO_INCREMENT,
  `id_attivita` bigint NOT NULL,
  `stato` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL DEFAULT 'APERTO',
  PRIMARY KEY (`id_gruppo_temporaneo`),
  UNIQUE KEY `uq_gruppo_attivita` (`id_attivita`),
  CONSTRAINT `fk_gruppo_attivita_storica` FOREIGN KEY (`id_attivita`) REFERENCES `identitaattivita` (`id_attivita`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_gruppo_stato` CHECK ((`stato` in (_utf8mb4'APERTO',_utf8mb4'CHIUSO')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `identitaattivita` (
  `id_attivita` bigint NOT NULL AUTO_INCREMENT,
  PRIMARY KEY (`id_attivita`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `identitautente` (
  `id_utente` bigint NOT NULL AUTO_INCREMENT,
  PRIMARY KEY (`id_utente`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `organizzatore` (
  `id_utente` bigint NOT NULL,
  `id_abilitazione` bigint NOT NULL AUTO_INCREMENT,
  `partita_iva` varchar(20) NOT NULL,
  `nome_esercizio` varchar(150) NOT NULL,
  `tipologia_esercizio` varchar(100) NOT NULL,
  `indirizzo_esercizio` varchar(255) NOT NULL,
  `descrizione_esercizio` text NOT NULL,
  `documento_gestione_esercizio` varchar(500) NOT NULL,
  `id_richiesta_organizzatore` bigint NOT NULL,
  PRIMARY KEY (`id_utente`),
  UNIQUE KEY `uq_organizzatore_abilitazione` (`id_abilitazione`),
  UNIQUE KEY `uq_organizzatore_partita_iva` (`partita_iva`),
  UNIQUE KEY `uq_organizzatore_richiesta` (`id_richiesta_organizzatore`),
  KEY `ix_organizzatore_richiesta_titolare` (`id_richiesta_organizzatore`,`id_utente`),
  CONSTRAINT `fk_organizzatore_cliente` FOREIGN KEY (`id_utente`) REFERENCES `cliente` (`id_utente`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_organizzatore_richiesta` FOREIGN KEY (`id_richiesta_organizzatore`, `id_utente`) REFERENCES `richiestaorganizzatore` (`id_richiesta_organizzatore`, `id_cliente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_organizzatore_descrizione` CHECK ((char_length(trim(`descrizione_esercizio`)) > 0)),
  CONSTRAINT `ck_organizzatore_documento` CHECK ((char_length(trim(`documento_gestione_esercizio`)) > 0)),
  CONSTRAINT `ck_organizzatore_indirizzo` CHECK ((char_length(trim(`indirizzo_esercizio`)) > 0)),
  CONSTRAINT `ck_organizzatore_nome` CHECK ((char_length(trim(`nome_esercizio`)) > 0)),
  CONSTRAINT `ck_organizzatore_partita_iva` CHECK ((char_length(trim(`partita_iva`)) > 0)),
  CONSTRAINT `ck_organizzatore_tipologia` CHECK ((char_length(trim(`tipologia_esercizio`)) > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `prenotazione` (
  `id_prenotazione` bigint NOT NULL AUTO_INCREMENT,
  `data_ora_prenotazione` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `stato` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL DEFAULT 'CONFERMATA',
  `id_attivita` bigint NOT NULL,
  `id_cliente` bigint NOT NULL,
  PRIMARY KEY (`id_prenotazione`),
  UNIQUE KEY `uq_prenotazione_cliente_attivita` (`id_cliente`,`id_attivita`),
  KEY `ix_prenotazione_attivita` (`id_attivita`),
  CONSTRAINT `fk_prenotazione_attivita_storica` FOREIGN KEY (`id_attivita`) REFERENCES `identitaattivita` (`id_attivita`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_prenotazione_cliente_storico` FOREIGN KEY (`id_cliente`) REFERENCES `identitautente` (`id_utente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_prenotazione_stato` CHECK ((`stato` in (_utf8mb4'CONFERMATA',_utf8mb4'ANNULLATA')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `richiestaorganizzatore` (
  `id_richiesta_organizzatore` bigint NOT NULL AUTO_INCREMENT,
  `id_cliente` bigint NOT NULL,
  `nome_esercizio` varchar(150) DEFAULT NULL,
  `tipologia_esercizio` varchar(100) DEFAULT NULL,
  `indirizzo` varchar(255) DEFAULT NULL,
  `partita_iva` varchar(20) DEFAULT NULL,
  `descrizione_esercizio` text,
  `documento` varchar(500) DEFAULT NULL,
  `data_ora_richiesta` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `stato` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL DEFAULT 'IN_ATTESA_DI_VERIFICA',
  `id_amministratore` bigint DEFAULT NULL,
  `motivazione_decisione` text,
  `data_ora_decisione` datetime(6) DEFAULT NULL,
  `id_cliente_pendente` bigint GENERATED ALWAYS AS ((case when (`stato` = _utf8mb4'IN_ATTESA_DI_VERIFICA') then `id_cliente` else NULL end)) STORED,
  PRIMARY KEY (`id_richiesta_organizzatore`),
  UNIQUE KEY `uq_richiesta_titolare` (`id_richiesta_organizzatore`,`id_cliente`),
  UNIQUE KEY `uq_richiesta_pendente` (`id_cliente_pendente`),
  KEY `ix_richiesta_cliente` (`id_cliente`),
  KEY `ix_richiesta_amministratore` (`id_amministratore`),
  CONSTRAINT `fk_richiesta_amministratore_storico` FOREIGN KEY (`id_amministratore`) REFERENCES `identitautente` (`id_utente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_richiesta_cliente_storico` FOREIGN KEY (`id_cliente`) REFERENCES `identitautente` (`id_utente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_richiesta_dati_esercizio` CHECK ((((`nome_esercizio` is null) and (`tipologia_esercizio` is null) and (`indirizzo` is null) and (`partita_iva` is null) and (`descrizione_esercizio` is null) and (`documento` is null)) or ((`nome_esercizio` is not null) and (char_length(trim(`nome_esercizio`)) > 0) and (`tipologia_esercizio` is not null) and (char_length(trim(`tipologia_esercizio`)) > 0) and (`indirizzo` is not null) and (char_length(trim(`indirizzo`)) > 0) and (`partita_iva` is not null) and (char_length(trim(`partita_iva`)) > 0) and (`descrizione_esercizio` is not null) and (char_length(trim(`descrizione_esercizio`)) > 0) and (`documento` is not null) and (char_length(trim(`documento`)) > 0)))),
  CONSTRAINT `ck_richiesta_esito` CHECK ((((`stato` = _utf8mb4'IN_ATTESA_DI_VERIFICA') and (`id_amministratore` is null) and (`motivazione_decisione` is null) and (`data_ora_decisione` is null)) or ((`stato` in (_utf8mb4'APPROVATA',_utf8mb4'RIFIUTATA')) and (`id_amministratore` is not null) and (`motivazione_decisione` is not null) and (char_length(trim(`motivazione_decisione`)) > 0) and (`data_ora_decisione` is not null)))),
  CONSTRAINT `ck_richiesta_stato` CHECK ((`stato` in (_utf8mb4'IN_ATTESA_DI_VERIFICA',_utf8mb4'APPROVATA',_utf8mb4'RIFIUTATA')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `segnalazione` (
  `id_segnalazione` bigint NOT NULL AUTO_INCREMENT,
  `descrizione` text NOT NULL,
  `stato` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL DEFAULT 'DA_ESAMINARE',
  `id_attivita` bigint NOT NULL,
  `id_mittente` bigint NOT NULL,
  `id_cliente_segnalato` bigint NOT NULL,
  `data_ora_segnalazione` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `id_amministratore` bigint DEFAULT NULL,
  `motivazione_decisione` text,
  `data_ora_decisione` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id_segnalazione`),
  KEY `ix_segnalazione_attivita` (`id_attivita`),
  KEY `ix_segnalazione_mittente` (`id_mittente`),
  KEY `ix_segnalazione_segnalato` (`id_cliente_segnalato`),
  KEY `ix_segnalazione_amministratore` (`id_amministratore`),
  CONSTRAINT `fk_segnalazione_amministratore_storico` FOREIGN KEY (`id_amministratore`) REFERENCES `identitautente` (`id_utente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_segnalazione_attivita_storica` FOREIGN KEY (`id_attivita`) REFERENCES `identitaattivita` (`id_attivita`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_segnalazione_mittente_storico` FOREIGN KEY (`id_mittente`) REFERENCES `identitautente` (`id_utente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_segnalazione_segnalato_storico` FOREIGN KEY (`id_cliente_segnalato`) REFERENCES `identitautente` (`id_utente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_segnalazione_descrizione` CHECK ((char_length(trim(`descrizione`)) > 0)),
  CONSTRAINT `ck_segnalazione_esito` CHECK ((((`stato` = _utf8mb4'DA_ESAMINARE') and (`id_amministratore` is null) and (`motivazione_decisione` is null) and (`data_ora_decisione` is null)) or ((`stato` in (_utf8mb4'CONFERMATA',_utf8mb4'ARCHIVIATA')) and (`id_amministratore` is not null) and (`motivazione_decisione` is not null) and (char_length(trim(`motivazione_decisione`)) > 0) and (`data_ora_decisione` is not null)))),
  CONSTRAINT `ck_segnalazione_partecipanti` CHECK ((`id_mittente` <> `id_cliente_segnalato`)),
  CONSTRAINT `ck_segnalazione_stato` CHECK ((`stato` in (_utf8mb4'DA_ESAMINARE',_utf8mb4'CONFERMATA',_utf8mb4'ARCHIVIATA')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `utenteregistrato` (
  `id_utente` bigint NOT NULL,
  `email` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
  `nome` varchar(100) NOT NULL,
  `cognome` varchar(100) NOT NULL,
  `password` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
  `numero_telefono` varchar(30) NOT NULL,
  PRIMARY KEY (`id_utente`),
  UNIQUE KEY `uq_utente_email` (`email`),
  CONSTRAINT `fk_utente_identita` FOREIGN KEY (`id_utente`) REFERENCES `identitautente` (`id_utente`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_utente_cognome` CHECK ((char_length(trim(`cognome`)) > 0)),
  CONSTRAINT `ck_utente_email` CHECK ((char_length(trim(`email`)) > 0)),
  CONSTRAINT `ck_utente_nome` CHECK ((char_length(trim(`nome`)) > 0)),
  CONSTRAINT `ck_utente_password` CHECK (regexp_like(`password`,_utf8mb4'^pbkdf2-sha256[$][0-9]+[$][A-Za-z0-9+/]+={0,2}[$][A-Za-z0-9+/]+={0,2}$',_utf8mb4'c')),
  CONSTRAINT `ck_utente_telefono` CHECK ((char_length(trim(`numero_telefono`)) > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET FOREIGN_KEY_CHECKS=1;
