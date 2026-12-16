# 🐰 Alice's Simple Quiz Maker

Applicazione web per creare, pubblicare e somministrare quiz scolastici divertenti, con dashboard insegnante, area studente e API REST.

![Alice's Simple Quiz Maker](images/quizmaker_dashboard.png)

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
![Java CI](https://github.com/saidone75/quizmaker-springboot/actions/workflows/build.yml/badge.svg)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_quizmaker_springboot&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_quizmaker_springboot)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_quizmaker_springboot&metric=reliability_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_quizmaker_springboot)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_quizmaker_springboot&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_quizmaker_springboot)

## 📚 Indice

- [Perché usarlo](#-perché-usarlo)
- [Caratteristiche principali](#-caratteristiche-principali)
- [Stack tecnologico](#-stack-tecnologico)
- [Avvio rapido](#-avvio-rapido)
- [Build e test](#-build-e-test)
- [Funzionalità web e API](#-funzionalità-web-e-api)
- [Sicurezza](#️-sicurezza)
- [Database e migration](#️-database-e-migration)
- [Contribuire](#-contribuire)

## 🎯 Perché usarlo

Alice's Simple Quiz Maker è pensato per chi desidera:

- creare quiz in pochi minuti;
- gestire studenti, risultati e tentativi in modo centralizzato;
- usare l'IA (opzionale) per generare domande a partire da un argomento o da allegati;
- usare immagini Wikimedia per quiz più visivi e coinvolgenti;
- condividere quiz tra insegnanti e riutilizzare materiali didattici.

## ✨ Caratteristiche principali

- Software libero e open source con licenza [GPLv3](https://www.gnu.org/licenses/gpl-3.0).
- Accesso **insegnante** con registrazione self-service e dashboard dedicata (`/teacher/...`).
- Gestione **multi-insegnante** con ruoli amministratore/non-amministratore, abilitazione account, reset password.
- Quiz a scelta multipla con **2, 3 o 4 risposte** oppure **vero/falso**.
- Generazione quiz con **OpenAI** (opzionale) e supporto allegati (`.pdf`, `.docx`, testo).
- Ricerca immagini Wikimedia con modalità **advanced** e **simple**, configurabile globalmente o per insegnante.
- Condivisione quiz verso più insegnanti.
- Gestione risultati con analytics e sblocco tentativi singolo studente o massivo.
- Badge per risultati, percorso e costanza, con premi a tema personalizzabili per ogni quiz.
- Raccolta personale dei badge per ogni studente, consultabile anche dal suo insegnante.
- Architettura Spring con migrazioni schema DB versionate via Liquibase.
- Backup schedulato database SQLite in produzione con retention configurabile.

## 🧰 Stack tecnologico

- Java **25**
- Spring Boot **4.2.x**
- Spring Security
- Thymeleaf
- JPA/Hibernate + Liquibase
- H2 (dev/docker) e SQLite (prod)
- Jetty (embedded server)
- DJL (Deep Java Library) + Hugging Face Tokenizers
- Motore locale PyTorch CPU (nessun servizio esterno richiesto per ricerca semantica)

## 🚀 Avvio rapido

In locale, con JDK 25 e Maven 3.9+, esegui dalla radice del progetto:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

In alternativa, con Docker Compose:

```bash
docker compose -f docker/docker-compose.yml up --build
```

Apri [localhost:8080](http://localhost:8080). Per il login insegnante in questi ambienti puoi usare `admin` / `changeme`.

Per installazione in produzione, migrazioni e configurazione, consulta la [guida all’installazione](docs/INSTALLAZIONE.md).

## 🏗️ Build e test

### Build

```bash
mvn clean package
```

Script alternativi:

- Build locale: `build.sh` (Linux/macOS) oppure `build.bat` (Windows)
- Build Docker: `build-docker.sh` (Linux/macOS) oppure `build-docker.bat` (Windows)

### Test

```bash
mvn test
```

### Smoke test end-to-end

Per validare rapidamente il flusso completo (teacher login, creazione studente, creazione quiz, pubblicazione, login studente e submit):

```bash
bb smoke
```

Variabili utili:

- `BASE_URL` (default `http://localhost:8080`)
- `ADMIN_USERNAME` (default `admin`)
- `ADMIN_PASSWORD` (default `changeme`)
- `SPRING_PROFILE` (default `dev`)
- `START_APP=0` per verificare un'applicazione già avviata; altrimenti il test avvia Maven e arresta l'app al termine.
- `DISABLE_TURNSTILE` (default `1`, applicato solo all'app avviata dal test)

Richiede Babashka, `curl` e, per l'avvio automatico, Maven e Java 25.
Il test usa sessioni separate per insegnante e studente, verifica la presenza del quiz pubblicato,
il punteggio e il blocco dopo la consegna, e rimuove il quiz e lo studente creati anche in caso di errore.
Per un'app già avviata, impostare credenziali valide: non vengono registrati nuovi insegnanti.

## 🌐 Funzionalità web e API

L’interfaccia rileva italiano e inglese dal browser. I link Italiano/English sono nella barra superiore. Latino, greco moderno e arabo si selezionano con `?lang=la`, `?lang=el` e `?lang=ar`. La scelta è conservata in un cookie. I contenuti dei quiz non vengono tradotti.

### Pagine web principali

| URL                                     | Accesso                       | Descrizione                                    |
|-----------------------------------------|-------------------------------|------------------------------------------------|
| `/`                                     | Pubblico / sessione studente  | Login studente + pagina quiz                   |
| `/discover`                               | Pubblico                      | Presentazione delle funzionalità e domande frequenti |
| `/teacher/login`                        | Pubblico                      | Login insegnante                               |
| `/teacher/register`                     | Pubblico                      | Registrazione insegnante                       |
| `/teacher`                              | Insegnante                    | Dashboard quiz                                 |
| `/teacher/students`                     | Insegnante                    | Gestione studenti                              |
| `/student/badges`                       | Studente                      | Raccolta personale dei badge                   |
| `/teacher/students/{studentId}/badges`   | Insegnante                   | Badge di uno studente della propria classe     |
| `/teacher/results`                      | Insegnante                    | Risultati + analytics + sblocco quiz           |
| `/teacher/logs`                         | Amministratore                | Visualizzazione log applicativi                |
| `/teacher/profile`                      | Insegnante                    | Cambio password personale                      |
| `/teacher/profile/theme`                | Insegnante                    | Salvataggio preferenza tema (POST)             |
| `/teacher/profile/image-upload`         | Insegnante                    | Abilitazione upload immagini (POST)            |
| `/teacher/profile/image-search-mode`    | Insegnante                    | Salvataggio modalità ricerca immagini (POST)   |
| `/teacher/quiz/new`                     | Insegnante                    | Editor nuovo quiz                              |
| `/teacher/quiz/{id}/edit`               | Insegnante                    | Editor modifica quiz                           |
| `/teacher/system`                       | Amministratore                | Pannello sistema                               |
| `/teacher/system/teachers`              | Amministratore                | Gestione insegnanti (ruoli, AI, stato)         |
| `/teacher/system/teachers/{id}/approve` | Amministratore                | Approva registrazione insegnante (POST)        |
| `/teacher/system/teachers/approve-all`  | Amministratore                | Approva tutte le registrazioni pendenti (POST) |
| `/teacher/about`                        | Amministratore                | Info build/runtime                             |

### Link brevi dei quiz anonimi

Il link da condividere e il QR code usano URL come `/q/kbmwzrpa`.
Il codice è casuale, persistente e riutilizzato per lo stesso quiz. I link precedenti
`/play/quizzes/{id}` continuano a funzionare. Disattivare l'accesso anonimo,
archiviare il quiz o disabilitare l'insegnante impedisce l'accesso anche tramite link breve.

Il servizio `ShortLinkService` associa codici a percorsi interni generici, senza dipendere
dai quiz o dal dominio. Per riutilizzarlo in altre applicazioni Spring/JPA, trasferire anche
`ShortLink`, `ShortLinkRepository`, `ShortLinkProperties` e la tabella della migrazione `016-short-links`.
Il controller `ShortLinkWebController` espone la risoluzione tramite redirect temporaneo.
Il servizio non offre un endpoint pubblico per creare link e non accetta URL esterni.

Regole per i nuovi codici:

- `SHORT_LINK_ALPHABET`: default `abcdefghijklmnopqrstuvwxyz`; da 2 a 62 lettere ASCII o cifre distinte.
- `SHORT_LINK_LENGTH`: default `8`; da 8 a 64 caratteri. Per alfabeti piccoli, aumentare la lunghezza per rendere i codici più difficili da indovinare.
- Le proprietà Spring equivalenti sono `app.short-links.alphabet` e `app.short-links.length`.
- Cambiare le regole non modifica né invalida i codici già salvati.

### Documentazione API

Consulta [API.md](API.md) per gli endpoint REST di quiz, badge, studenti e log.

## 🛡️ Sicurezza

- Token CSRF associato alla sessione (eccetto H2 console).
- Login insegnante con blocco temporaneo dopo troppi tentativi falliti.
- Login studente protetto da rate-limit su IP e keyword.
- Registrazione insegnante rate-limited con integrazione Turnstile (se abilitato).
- Ruoli applicativi: `ROLE_STUDENT`, `ROLE_TEACHER`, `ROLE_ADMIN`.

## 🗃️ Database e migration

Le migration Liquibase sono in `src/main/resources/db/changelog/`.

Quando modifichi lo schema:

1. crea un nuovo file XML incrementale;
2. includilo in `db.changelog-master.xml`.

## 🤝 Contribuire

Consulta [CONTRIBUTING.md](CONTRIBUTING.md).

## 📜 Licenza

Copyright (c) 2026 Miss Alice & Saidone

Distribuito sotto GNU General Public License v3.0. Vedi [LICENSE](LICENSE).
