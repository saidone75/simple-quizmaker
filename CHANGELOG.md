# Changelog

Tutte le modifiche rilevanti a questo progetto saranno documentate in questo file.

Il formato è basato su [Keep a Changelog](https://keepachangelog.com/it-IT/1.1.0/),
e questo progetto aderisce al [Semantic Versioning](https://semver.org/lang/it/).

Le release sono elencate dalla più recente alla più vecchia; date e contenuti
si riferiscono ai tag Git. Le modifiche successive all'ultimo tag sono raccolte
in **Non rilasciato**.

## [Non rilasciato]

### Aggiunto

- Ambiente Docker locale con PostgreSQL e opzione `noqm` per eseguire Quiz Maker sul computer.

- Cataloghi completi di traduzione per latino, greco moderno e arabo. Selezionabili tramite URL con `?lang=la`, `?lang=el` e `?lang=ar`.
- Interfaccia in italiano e inglese, con rilevamento della lingua del browser, selettore e preferenza salvata in un cookie. Tradotti pagine, player, messaggi JavaScript e del server; i contenuti dei quiz restano invariati.

### Modificato

- Distinto lo stato dell’accesso anonimo nella dashboard con sfondi diversi per l’icona e testo accessibile.

- Spostato nella barra superiore il selettore Italiano/English.

- Uniformate le chiavi dei messaggi i18n con nomi brevi e semantici, mantenendo invariati i testi.

### Corretto

- Legato alla sessione il token CSRF usato per il logout, evitando interferenze con i cookie di altre applicazioni su localhost.
- Inizializzata la sessione CSRF prima di renderizzare le pagine di accesso e registrazione, anche dopo il logout.

## [1.4.1] - 2026-12-13

### Aggiunto

- QR code per accedere al sito dalla pagina di login studenti, apribile e richiudibile cliccando sul coniglio.
- URL brevi persistenti per i quiz anonimi, usati anche nei QR code. Servizio riutilizzabile per percorsi interni generici, con alfabeto e lunghezza configurabili (default: 8 lettere minuscole); mantenuti i link precedenti e le regole di accesso dei quiz.
- Quiz anonimi aperti tramite link e QR code, attivabili separatamente dalla pubblicazione per la classe. Player senza login, punteggio calcolato solo nel browser e ripetizioni libere, senza salvataggio di risposte, risultati, badge o statistiche.

### Modificato

- Aggiornato Spring Boot alla versione 4.2.0.
- Aggiornati DJL alla versione 0.41.0 e PyTorch JNI alla versione 2.7.1-0.41.0.
- Aggiornati Datafaker alla versione 3.0.0 ed Error Prone Annotations alla versione 2.53.0.
- Aggiornati Versions Maven Plugin alla versione 2.26.0 e CodeQL Action alla versione 4.39.5.

### Corretto

- Allineata la larghezza delle card dei quiz ai pulsanti della dashboard anche con accesso anonimo abilitato; i comandi vanno a capo sugli schermi stretti.
- Resa esplicita la modalità anonima nel player e aggiornati gli URL degli script per evitare versioni in cache: completamento locale con musica e coriandoli, senza consegna al server.
- Ripristinato il login degli insegnanti preesistenti su SQLite: la migrazione `015-public-preferences-backfill` inizializza a falso le preferenze di accesso anonimo rimaste nulle, preservando quelle già impostate.

### Aggiornamento

- Applicare la migrazione Liquibase `016-short-links`: aggiunge la tabella dei link brevi.
- Applicare la migrazione Liquibase `015-public-preferences-backfill`: corregge i valori nulli delle preferenze di accesso anonimo.
- Applicare la migrazione Liquibase `014-teacher-public-quizzes-preference`: aggiunge la preferenza insegnante per i quiz anonimi.
- Applicare la migrazione Liquibase `013-public-quizzes`: aggiunge l’accesso anonimo ai quiz.

## [1.4.0] - 2026-11-19

### Aggiunto

- Musica di completamento e coriandoli alla consegna del quiz.
- Bloccate le modifiche ai quiz pubblicati nell'editor e nelle API: l'insegnante deve prima spubblicarli tramite il controllo già presente nella dashboard.
- Versione progressiva dei quiz, aggiornata quando cambiano le domande e salvata nelle consegne. Le consegne relative a una versione precedente sono segnalate a studenti e insegnanti; il risultato resta disponibile, mentre la revisione delle risposte è disabilitata.

### Modificato

- Portati compilazione e workflow CI a Java 25, allineandoli al runtime Docker e di produzione; aggiornati i requisiti di sviluppo e il controllo Maven Enforcer.
- Resi grigi e bloccati i pulsanti Modifica, Archivia ed Elimina dei quiz pubblicati nella dashboard, con messaggi specifici al clic. L'accesso diretto all'editor di un quiz pubblicato rimanda alla dashboard.
- Aggiornato il tooltip del controllo di pubblicazione: “Pubblica per gli studenti” per i quiz non pubblicati e “Nascondi agli studenti” per quelli pubblicati, con aggiornamento immediato al cambio di stato.

### Corretto

- Corretti i cicli di reindirizzamento dopo il login degli studenti.
- Conservate le risposte quando la consegna fallisce, con pulsante per ritentare, recupero dopo la riapertura della pagina e messaggi comprensibili per rete, timeout, sessioni scadute e risposte HTML. Una consegna già salvata viene riconosciuta senza duplicare i tentativi.
- Revocate tutte le sessioni aperte dell’insegnante dopo il commit del reset amministrativo della password.
- La rimozione di un’immagine nell’editor modifica solo la bozza fino al salvataggio del quiz. Le API impediscono di eliminare immagini ancora usate da quiz salvati; la pulizia automatica rimuove quelle non più referenziate.
- Aggiornata la data di consegna quando uno studente rifà un quiz sbloccato, mantenendola coerente con il nuovo tentativo e senza modificarla al solo sblocco.
- Uniformati gli stili condivisi delle pagine e rimossi i riferimenti a variabili CSS inesistenti; centralizzati bordi e spaziature della tabella studenti.
- Ripristinato il focus visibile dei campi, resi adattabili gli input della parola chiave e consentito lo scorrimento delle modali sugli schermi bassi.
- Neutralizzato l'HTML nel campo emoji delle domande durante la riproduzione dei quiz.
- Revocate le sessioni aperte degli insegnanti dopo una modifica all'abilitazione o al ruolo amministratore.
- Rimossi i file immagine degli upload falliti o annullati dalla transazione; preservate per almeno 24 ore le immagini appena caricate e non ancora associate a un quiz.
- Escluse le consegne obsolete dalle statistiche della versione attuale, per evitare confronti con domande modificate.

### Aggiornamento

- Applicare la migrazione Liquibase `011-quiz-versions`: aggiunge la versione a quiz e consegne.
- Applicare la migrazione Liquibase `012-question-image-created-at`: aggiunge la data di caricamento delle immagini.

## [1.3.0] - 2026-11-10

### Aggiunto

- Pannello collassabile “Badge della classe” nella gestione studenti per abilitare i badge di percorso e costanza e personalizzarne le soglie, conservando i premi già acquisiti.
- Possibilità per gli studenti di rivedere i quiz completati e le risposte date in sola lettura, mantenendo lo sblocco dell'insegnante necessario per un nuovo tentativo.

### Modificato

- Riuniti introduzione e contenuti della pagina discover in un'unica card.
- Semplificata la pagina dei badge dello studente e migliorata l'accessibilità di form e messaggi di stato.
- Aggiornati Spring Boot alla versione 4.1.2, DJL alla versione 0.40.0, PyTorch JNI alla versione 2.7.1-0.40.0, Apache Tika alla versione 4.2.0 ed Enforcer alla versione 3.7.0.
- Aggiornati gli strumenti di analisi e CI.
- Spostata la documentazione delle API in `API.md`.

### Corretto

- Mostrati messaggi comprensibili durante la generazione AI per allegati troppo grandi, sessioni scadute, timeout e risposte non JSON del server.
- Migliorata la stabilità e ridotto il consumo di memoria di rate limiter, upload, ricerche immagini, pulizia notturna ed estrazione degli allegati.
- Resi espliciti i permessi dei file temporanei; corretti problemi di serializzazione e chiamate interne ai metodi transazionali.

### Aggiornamento

- Applicare la migrazione Liquibase `010-class-badge-settings`: aggiunge le impostazioni dei badge della classe.
- Per mantenere la directory dei backup esistente, impostare `DB_BACKUP_DIRECTORY=./backups` o il percorso già utilizzato.

## [1.2.1] - 2026-10-27

### Modificato

- Impostato `all-MiniLM-L6-v2` come modello predefinito per la ricerca semantica delle immagini, al posto di `paraphrase-multilingual-MiniLM-L12-v2`.
- Riscritto lo smoke test end-to-end in Clojure con Babashka, con verifica del risultato e pulizia dei dati creati.

### Corretto

- Risolto il conflitto di convergenza tra Liquibase e Apache POI allineando `commons-collections4` alla versione 4.6.0.

## [1.2.0] - 2026-10-25

### Aggiunto

- Selezione del formato dei quiz: scelta multipla con 2, 3 o 4 risposte oppure vero/falso.

### Modificato

- Migliorata la spaziatura dei campi nell'editor dei quiz.
- Semplificato il codice Java e JavaScript.
- Aggiornato il nome dell'applicazione Spring da `quizmaker` a `simple-quizmaker`.
- Aggiornati Deep Java Library (DJL) alla versione 0.39.0, PyTorch JNI alla versione 2.7.1-0.39.0 e Apache POI alla versione 6.0.0.
- Aggiornati Error Prone Annotations alla versione 2.50.0, Versions Maven Plugin alla versione 2.23.0 e il workflow CodeQL alla versione 4.39.0.

### Corretto

- Creazione di backup SQLite coerenti tramite `VACUUM INTO`.
- Resa esplicita la gestione delle Promise di visualizzazione dei risultati nel player dei quiz.

## [1.1.0] - 2026-10-13

### Aggiunto

- Badge studente per risultati, percorso e costanza, con premi personalizzabili per ogni quiz.
- Generazione dei badge assistita dall'AI e raccolta personale consultabile dallo studente e dal suo insegnante.
- Pagina pubblica `/discover` per la sezione Discover.
- Metadati SEO, `robots.txt` e `sitemap.xml`.

### Modificato

- Aggiornata la pagina di login e uniformati footer, colori dei temi e stile della pagina Discover.
- Aggiornate le dipendenze e gli strumenti di build e CI.
- Ampliata la documentazione delle funzionalità e della configurazione.

### Corretto

- Migliorata la normalizzazione delle parole chiave per le immagini nella generazione AI dei quiz.
- Aggiornate le verifiche del reindirizzamento al login per i badge studente.

## [1.0.5] - 2026-10-10

### Modificato

- Aggiornato il modello OpenAI predefinito a `gpt-6-luna` e rimosso il parametro `temperature` dalle richieste di generazione quiz.
- Aggiornato Apache Tika alla versione 4.1.0 e aggiornati i workflow CI.

### Corretto

- Corretti i controlli di autorizzazione e proprietà delle immagini delle domande nei quiz condivisi, inclusa la pulizia delle immagini orfane.

## [1.0.4] - 2026-09-20

### Modificato

- Aggiornata Deep Java Library (DJL) alla versione 0.38.0.

## [1.0.3] - 2026-08-26

### Modificato

- Aggiornati Spring Boot alla versione 4.1.1 e Apache Tika alla versione 4.0.0.

### Corretto

- Reso esplicito il fuso orario di sistema per le date di quiz, condivisioni, backup e risposte di errore.

## [1.0.2] - 2026-08-11

### Modificato

- Aggiornati Spring Boot alla versione 4.1.0, Apache Tika alla versione 3.3.2, PDFBox alla versione 3.0.8 e Datafaker alla versione 2.7.0.
- Aggiornato Maven Enforcer Plugin alla versione 3.6.3.

## [1.0.1] - 2026-05-24

### Modificato

- Migliorata l'animazione del coniglio durante il caricamento.

### Corretto

- Impostata la data di ultima modifica dei file di backup al momento della loro creazione.

## [1.0.0] - 2026-05-07

### Aggiunto

- Prima release pubblica di **Alice's Simple Quiz Maker**.
- Area insegnante con autenticazione, dashboard e gestione del profilo.
- Editor quiz con gestione di domande e opzioni di risposta.
- Area studente per accesso e compilazione dei quiz.
- Gestione studenti, tracciamento risultati e revisione tentativi quiz.
- API REST per quiz, studenti e sottomissioni.
- Generazione quiz assistita dall'AI tramite integrazione OpenAI (opzionale).
- Estrazione testo da documenti per supportare la generazione assistita dei quiz.
- Supporto alla ricerca immagini Wikimedia (semplice o semantica).
- Supporto al caricamento e alla gestione immagini delle domande.
- Protezioni di login (rate limiting e mitigazione brute-force).
- Supporto opzionale a Cloudflare Turnstile CAPTCHA.
- Migrazioni database e versionamento schema con Liquibase.
- Profili di esecuzione per ambienti `dev`, `docker` e `prod`.
- Backup schedulato di SQLite per l'ambiente di produzione.

### Stack tecnologico

- Java 21, Spring Boot 4, Spring Security e Thymeleaf.
- JPA/Hibernate e Liquibase.
- Database H2 per `dev`/`docker`, SQLite per `prod`.
- Runtime embedded Jetty.

[Non rilasciato]: https://github.com/saidone75/simple-quizmaker/compare/v1.4.1...HEAD
[1.4.1]: https://github.com/saidone75/simple-quizmaker/compare/v1.4.0...v1.4.1
[1.4.0]: https://github.com/saidone75/simple-quizmaker/compare/v1.3.0...v1.4.0
[1.3.0]: https://github.com/saidone75/simple-quizmaker/compare/v1.2.1...v1.3.0
[1.2.1]: https://github.com/saidone75/simple-quizmaker/compare/v1.2.0...v1.2.1
[1.2.0]: https://github.com/saidone75/simple-quizmaker/compare/v1.1.0...v1.2.0
[1.1.0]: https://github.com/saidone75/simple-quizmaker/compare/v1.0.5...v1.1.0
[1.0.5]: https://github.com/saidone75/simple-quizmaker/compare/v1.0.4...v1.0.5
[1.0.4]: https://github.com/saidone75/simple-quizmaker/compare/v1.0.3...v1.0.4
[1.0.3]: https://github.com/saidone75/simple-quizmaker/compare/v1.0.2...v1.0.3
[1.0.2]: https://github.com/saidone75/simple-quizmaker/compare/v1.0.1...v1.0.2
[1.0.1]: https://github.com/saidone75/simple-quizmaker/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/saidone75/simple-quizmaker/releases/tag/v1.0.0
