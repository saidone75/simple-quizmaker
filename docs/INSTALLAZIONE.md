# Installazione di Alice’s Simple Quiz Maker

[Torna al README](../README.md)

## Scegliere l’ambiente

| Profilo | Database | Uso |
| --- | --- | --- |
| `dev` | H2 in memoria | Sviluppo e prove locali |
| `docker` | H2 in memoria | Prove rapide in container |
| `prod` | SQLite su disco | Installazione persistente dietro HTTPS |

Con H2 in memoria i dati si perdono quando l’applicazione si arresta.

## Avvio locale da sorgente

Installa JDK 25 e Maven 3.9 o successivo. Verifica con `java -version` e `mvn -version` che anche Maven usi Java 25.

```bash
git clone https://github.com/saidone75/simple-quizmaker.git
cd simple-quizmaker
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Apri [l’applicazione](http://localhost:8080) per accedere come studente o il [login insegnante](http://localhost:8080/teacher/login) per amministrare i quiz. In `dev` e `docker` il bootstrap crea l’amministratore `admin` con password `changeme`, salvo valori diversi in `ADMIN_USERNAME` e `ADMIN_PASSWORD`.

La [console H2](http://localhost:8080/h2-console) usa JDBC URL `jdbc:h2:mem:quizmakerdb`, utente `sa` e password vuota. Il profilo `dev` usa le chiavi di prova Turnstile. Per avviare senza CAPTCHA durante lo sviluppo, imposta `TURNSTILE_ENABLED=false`.

Puoi usare anche `run.sh` su Linux/macOS o `run.bat` su Windows per lo sviluppo. Per creare il JAR eseguibile, usa `mvn clean package` o gli script `build.sh` e `build.bat`.

## Avvio con Docker Compose

Installa Docker con Compose. Dalla radice del progetto esegui:

```bash
docker compose -f docker/docker-compose.yml up --build -d
docker compose -f docker/docker-compose.yml logs -f quizmaker
```

Il container espone l’app su [localhost:8080](http://localhost:8080). Per arrestarlo usa `docker compose -f docker/docker-compose.yml down`. Il Compose incluso usa il profilo `docker` con H2 in memoria. Per un’installazione persistente usa il profilo `prod` con SQLite e directory persistenti per database, immagini e backup.

## Installazione su Windows

Installa il JDK 25 e Maven 3.9 o successivo. Imposta `JAVA_HOME` sulla directory del JDK e aggiungi al `Path` le directory `bin` del JDK e di Maven. Apri una nuova finestra PowerShell e verifica `java -version` e `mvn -version`.

Dalla directory del progetto, avvia l’app con il database temporaneo H2:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Apri [localhost:8080](http://localhost:8080) per usare l’app o [il login insegnante](http://localhost:8080/teacher/login) per amministrare i quiz. Per Docker Compose su Windows, usa Docker Desktop con i container Linux e segui la procedura della sezione precedente.

Per conservare i dati su disco, crea il JAR con `mvn -Pprod -DskipTests -Dlicense.skip=true clean package` oppure `.\build.bat`. Copia il JAR eseguibile da `target` in `C:\QuizMaker\quizmaker.jar`. Per una prima prova in locale con SQLite, lancia questi comandi in PowerShell:

```powershell
Set-Location C:\QuizMaker
New-Item -ItemType Directory -Force data, upload, backups, log | Out-Null
$env:PROD_SQLITE_DB_URL = 'jdbc:sqlite:C:/QuizMaker/data/quizmaker.db'
$env:ADMIN_PASSWORD = 'sostituisci-con-una-password-temporanea'
$env:LIQUIBASE_ENABLED = 'true'
$env:SESSION_COOKIE_SECURE = 'false'
java "-Dquizmaker.bootstrap.default-admin=true" -jar .\quizmaker.jar --spring.profiles.active=prod --server.address=127.0.0.1
```

Accedi con l’utente `admin` e cambia la password iniziale. Agli avvii successivi rimuovi il flag di bootstrap e la variabile `ADMIN_PASSWORD`. Abilita Liquibase quando devi applicare nuove migrazioni. Per un’installazione raggiungibile in rete, configura HTTPS e lascia attivo il cookie `Secure`.

## Installazione in produzione con il JAR

1. Compila il JAR dalla versione che vuoi installare con `mvn clean package`. Copia il JAR eseguibile da `target/` nella directory dell’installazione, ad esempio `/opt/quizmaker/quizmaker.jar`.
2. Installa Java 25 sul server. Esegui l’app dalla directory dell’installazione con un utente di servizio che possa scrivere nelle directory di database, upload, backup e log.
3. Configura un reverse proxy HTTPS davanti all’app. Il profilo `prod` usa cookie di sessione `Secure` e `SameSite=Strict`. Per un’istanza di prova su HTTP locale con profilo `prod`, puoi impostare `SESSION_COOKIE_SECURE=false`.
4. Al primo avvio, abilita Liquibase per creare lo schema. Se il database non ha ancora un amministratore, abilita il bootstrap una sola volta tramite la proprietà JVM `quizmaker.bootstrap.default-admin`.

Esempio per una nuova installazione Linux. Sostituisci la password di esempio con una password temporanea prima dell’avvio.

```bash
cd /opt/quizmaker
mkdir -p data upload backups log
export PROD_SQLITE_DB_URL=jdbc:sqlite:/opt/quizmaker/data/quizmaker.db
export ADMIN_USERNAME=admin
export ADMIN_PASSWORD='sostituisci-con-una-password-temporanea'
LIQUIBASE_ENABLED=true java -Dquizmaker.bootstrap.default-admin=true -jar quizmaker.jar --spring.profiles.active=prod
```

Accedi a `/teacher/login` e cambia la password iniziale. Il bootstrap registra la password iniziale nel log, quindi proteggi l’accesso ai log e usa una password temporanea. Agli avvii successivi puoi rimuovere le variabili `ADMIN_USERNAME` e `ADMIN_PASSWORD` e avviare così:

```bash
java -jar quizmaker.jar --spring.profiles.active=prod
```

Mantieni la configurazione di `PROD_SQLITE_DB_URL` negli avvii successivi. Il percorso predefinito è `./data/quizmaker.db`, relativo alla directory da cui avvii il processo. Lo stesso vale per `./upload`, `./backups` e `./log` con la configurazione predefinita.

## Usare PostgreSQL o un altro database

### Ambiente Docker locale

Esegui `./run-docker.sh start` su Linux/macOS o `.\run-docker.bat start` su Windows per avviare Quiz Maker e PostgreSQL. L’app risponde su `http://localhost:8080`. Usa `noqm` come argomento per lasciare acceso solo PostgreSQL, anche se Quiz Maker era già in esecuzione nel compose. Dal progetto puoi quindi avviare l’app sul computer con:

```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=dev,postgres"
```

Per impostazione predefinita PostgreSQL risponde su `127.0.0.1:5432` con database, utente e password `quizmaker`. `QM_POSTGRES_PORT` e `QM_POSTGRES_PASSWORD` vanno impostate con gli stessi valori per Docker e per l’avvio locale. `QM_HTTP_PORT` cambia la porta pubblicata dal container dell’app. Entrambi gli script accettano questi comandi:

| Comando | Effetto |
| --- | --- |
| `build` | Costruisce l’immagine di Quiz Maker. |
| `start [noqm]` | Avvia l’ambiente e segue i log. |
| `build_start [noqm]` | Arresta l’ambiente e lo ricrea, poi segue i log. |
| `stop` | Arresta l’ambiente conservando i volumi. |
| `purge` | Arresta l’ambiente ed elimina i volumi del database e degli upload. |
| `tail` | Segue i log. |
| `on` | Avvia solo Quiz Maker. PostgreSQL deve essere già pronto. |
| `off` | Ferma solo Quiz Maker, lasciando attivo PostgreSQL. |

Senza argomenti, lo script mostra la guida. La scorciatoia `noqm` avvia solo PostgreSQL in background. `logs` è un alias di `tail`.

Il profilo `postgres` include il driver JDBC nel JAR e usa `stringtype=unspecified` nell’URL predefinito. Il parametro permette a PostgreSQL di ricavare il tipo delle colonne UUID e timestamp quando i valori sono inviati come stringhe.

### Collegamento a un server PostgreSQL

Da una sessione `psql` aperta con un amministratore PostgreSQL, crea un utente dedicato e un database vuoto:

```sql
CREATE ROLE quizmaker LOGIN;
\password quizmaker
CREATE DATABASE quizmaker OWNER quizmaker;
```

Compila con `mvn -Pprod -DskipTests -Dlicense.skip=true clean package` e copia il JAR eseguibile nella directory dell’installazione. Imposta queste variabili nell’ambiente del processo, sostituendo host e password con i valori della tua installazione:

| Variabile | Valore di esempio |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/quizmaker?stringtype=unspecified` |
| `SPRING_DATASOURCE_DRIVER_CLASS_NAME` | `org.postgresql.Driver` |
| `SPRING_DATASOURCE_USERNAME` | `quizmaker` |
| `SPRING_DATASOURCE_PASSWORD` | Password del ruolo PostgreSQL |
| `SPRING_JPA_DATABASE_PLATFORM` | `org.hibernate.dialect.PostgreSQLDialect` |
| `LIQUIBASE_ENABLED` | `true` al primo avvio e per le migrazioni successive |
| `DB_BACKUP_ENABLED` | `false` |

Avvia il JAR con il profilo `prod` e segui la stessa procedura di bootstrap per creare il primo amministratore. Il changelog Liquibase contiene configurazioni per PostgreSQL, inclusi i tipi `UUID` e `JSONB`. Prova le migrazioni su un database vuoto e verifica login, creazione di un quiz e salvataggio dei risultati prima di adottare questa configurazione. Il backup integrato è specifico per SQLite. Per PostgreSQL configura backup separati, ad esempio con `pg_dump`.

Per passare da un’installazione SQLite esistente a PostgreSQL serve trasferire i dati separatamente. Liquibase prepara lo schema di destinazione. Altri motori richiedono il relativo driver JDBC, un dialetto Hibernate e migrazioni compatibili, inclusi i tipi usati per UUID e dati JSON.

## Aggiornamenti

1. Leggi la voce della versione da installare nel [changelog](../CHANGELOG.md).
2. Arresta l’app e salva una copia del database e delle immagini caricate.
3. Sostituisci il JAR e, se la release contiene migrazioni, avvialo con `LIQUIBASE_ENABLED=true`. Liquibase applica le migrazioni ancora mancanti al database configurato.
4. Verifica i log, il login insegnante e l’apertura di un quiz. Negli avvii ordinari puoi tornare al valore predefinito di Liquibase in produzione, disabilitato.

## Configurazione opzionale

Per usare la generazione con OpenAI, imposta `OPENAI_API_KEY` nell’ambiente del processo e abilita la funzione per l’insegnante. Per usare Turnstile in produzione, imposta `TURNSTILE_ENABLED=true` e configura entrambe le chiavi. Le opzioni principali sono riportate qui sotto.

## Variabili d'ambiente principali

| Variabile                            | Default                                           | Descrizione                                   |
|--------------------------------------|---------------------------------------------------|-----------------------------------------------|
| `ADMIN_USERNAME`                     | `admin`                                           | Username amministratore iniziale              |
| `ADMIN_PASSWORD`                     | `changeme`                                        | Password amministratore iniziale              |
| `PROD_SQLITE_DB_URL`                 | `jdbc:sqlite:./data/quizmaker.db`                 | Percorso DB SQLite in produzione                  |
| `OPENAI_API_KEY`                     | vuota                                             | API key OpenAI                                |
| `OPENAI_MODEL`                       | `gpt-6-luna`                                    | Modello per generazione quiz                  |
| `AI_EMBEDDING_MODEL_URL`             | `djl://.../all-MiniLM-L6-v2` | Modello locale per embedding                  |
| `AI_GENERATION_MAX_QUESTIONS`        | `20`                                              | Numero massimo domande generate               |
| `AI_GENERATION_MAX_ATTACHMENT_CHARS` | `60000`                                           | Max caratteri estratti da allegato (lettura interrotta al limite)            |
| `AI_EXTRACTION_MAX_PDF_PAGES` | `2000` | Pagine PDF massime da elaborare durante l’estrazione |
| `AI_EXTRACTION_MAX_DOCX_XML_BYTES` | `67108864` (64 MB) | XML DOCX decompresso massimo letto; immagini e altri allegati interni esclusi |
| `AI_GENERATION_MAX_ATTEMPTS`         | `2`                                               | Tentativi massimi di generazione/validazione  |
| `AI_IMAGE_SEARCH_TIMEOUT` | `5m` | Tempo massimo complessivo per le immagini di un quiz; immagini mancanti omesse |
| `UPLOAD_DIRECTORY`                   | `./upload`                                        | Directory file upload immagini quiz           |
| `TURNSTILE_ENABLED`                  | `false` (`true` in dev)                           | Abilita CAPTCHA Turnstile                     |
| `TURNSTILE_SITE_KEY`                 | vuota (o test key in dev)                         | Site key Turnstile                            |
| `TURNSTILE_SECRET_KEY`               | vuota (o test key in dev)                         | Secret key Turnstile                          |
| `TURNSTILE_VERIFY_URL`               | endpoint Cloudflare                               | URL verifica Turnstile                        |
| `DB_BACKUP_ENABLED`                  | `false` (`true` in prod)                          | Abilita job backup SQLite                     |
| `DB_BACKUP_CRON`                     | `0 0 2 * * *`                                     | Pianificazione backup                         |
| `DB_BACKUP_DIRECTORY`                | `./backups`                                       | Directory output backup                       |
| `DB_BACKUP_RETENTION_COUNT`          | `30`                                              | Numero backup mantenuti                       |
| `IMAGE_CLEANUP_ENABLED`              | `true`                                            | Abilita job pulizia immagini non referenziate |
| `IMAGE_CLEANUP_CRON`                 | `0 0 3 * * *`                                     | Pianificazione pulizia immagini               |
| `SESSION_COOKIE_SECURE`              | `true` (prod)                                     | Cookie di sessione solo HTTPS                 |

