<img align="right" width="250" height="47" src="../../images/Gematik_Logo_Flag_With_Background.png"/><br/>

# VSDM 2.0 Testsuite

## Einleitung

Die vorliegende Testsuite beinhaltet verschiedene E2E- und IT-Tests, welche die Funktionen des Fachdienstes VSDM 2.0
prüfen und sich an der gematik Spezifikation für den Fachdienst VSDM 2.0 (gemSpec_VSDM_2) orientieren. Die Testfälle
sind mittels Gherkin beschrieben und werden durch das Cucumber und Serenity-Framework zur Ausführung gebracht.
Zusätzlich wird das Tiger-Framework der gematik zur Visualisierung und Auswertung der Tests verwendet.

Die PoPP-Token-Pruefungen verwenden die gemeinsame Library
[`popp-test-support`](../../lib/popp-test-support/README.md). Die VSDM-spezifischen
Erwartungen an Issuer und Berufs-OIDs sowie die Token-Speicherung bleiben in der Testsuite.

### Screenplay Pattern

Die Implementierung der Testschritte folgt dem sogenannten Screenplay Pattern von Serenity. Im Zentrum steht der Actor,
hier das Primärsystem, welcher bestimmte Fähigkeiten (abilities) besitzt, um bestimmte Aufgaben (tasks) übernehmen zu
können. Schließlich kann der Actor auch Fragen (questions) beantworten, welche die Ergebnisse der Aufgaben prüfen.

* Actor → HCCS (Healthcare Client System)
* Abilities → API-Knowledge
* Tasks → API-Requests
* Questions → API-Responses

## Docker-free Compose unit tests

`ComposeTest` reads `infra/docker/compose-local.yaml` and its nested backend includes.
For each of `backend-only`, `full`, and `ps-only`, it checks service selection, required dependencies, healthcheck prerequisites,
dependency cycles, and declared networks and named volumes. It does not invoke Docker, start
containers, or require a local `.env` file.
It also checks profile-specific protected-resource metadata mounts, source-file existence, and PEP DNS aliases.

Run it from the repository root:

```shell
./mvnw -pl test/vsdm-testsuite -am -Dtest=ComposeTest -Dsurefire.failIfNoSpecifiedTests=false test
```

These are static regression checks, not a guarantee of runtime readiness: image availability,
environment interpolation, other bind-mounted files, port availability, and application health are not checked.

## Vorbedingungen

Alle Tests der VSDM 2.0 Testsuite verwenden aktuell die simulierten Dienste des TI 2.0 TestHubs. Dieser besteht aus
den folgenden Komponenten:

* Card Client Simulator
* ZETA Client SDK
* PoPP Client Simulator
* VSDM Client Simulator
* ZETA Server SDK (PDP, PEP)
* PoPP Server Mock (PoPP Token Generator)
* VSDM Server Simulator

Sämtliche Tests der VSDM-Testsuite setzen diese simulierten Dienste voraus. Diese können mit folgenden Befehlen als
Docker-Container gestartet werden: (Die Befehle sollten im Projekt-Root-Verzeichnis ausgeführt werden.)

### Bauen der Docker-Images
```
./mvnw clean install -Pdocker -DskipTests
```
### Start der Docker-Container
```
docker compose -f ./infra/docker/compose-local.yaml --profile full up -d --wait --remove-orphans
```

### Profile

Der TestHub unterstützt verschiedene Docker Compose Profile. Diese Profile ermöglichen es, je nach Anwendungsfall
unterschiedliche Kombinationen von Diensten zu starten. Die folgenden Profile werden aktuell unterstützt:

**Tabelle: Dockerprofile**

| Bezeichnung | Einsatz             | Anmerkung                                                                                                                  |
|:------------|:--------------------|:---------------------------------------------------------------------------------------------------------------------------|
| full        | Lokale Testumgebung | Dieses Profil startet alle Module des Testhubs und kann zur Durchführung von E2E-, ERROR- und PERF-Tests verwendet werden. |
| backend-only | Lokale Backend-Dienste | Dieses Profil startet die Backend-Komponenten ohne Client-Module. |
| ps-only     | Remote Testumgebung | Dieses Profil startet alle Client-Module und kann für die Zulassungstests verwendet werden.                                | 

### OAuth Protected Resource Metadata

Die Profile `full` und `backend-only` verwenden getrennte Dateien fuer VSDM und PoPP:

| Profil | VSDM | PoPP |
|:-------|:-----|:-----|
| full | `infra/docker/backend/zeta/well-known/oauth-protected-resource` | `infra/docker/backend/zeta-popp/well-known/oauth-protected-resource` |
| backend-only | `infra/docker/backend/zeta/well-known-backend-only/oauth-protected-resource` | `infra/docker/backend/zeta-popp/well-known-backend-only/oauth-protected-resource` |

Die Dateien sind anfangs inhaltsgleich und koennen unabhaengig angepasst werden. Pro PEP wird nur das
Verzeichnis des gewaehlten Profils schreibgeschuetzt unter `/srv/.well-known/` eingebunden.
Die PEP-Dienste heissen in `backend-only` `vsdm-zeta-pep-backend-only` und `popp-zeta-pep-backend-only`;
ihre bisherigen DNS-Namen bleiben als Netzwerk-Aliasse erhalten. `ps-only` bleibt unveraendert und startet
keine PEPs. `full` und `backend-only` sind alternative Betriebsarten und duerfen nicht gleichzeitig
aktiviert werden. Beim Profilwechsel `--remove-orphans` verwenden, damit die PEPs des vorherigen Profils
entfernt werden:

```shell
docker compose -f ./infra/docker/compose-local.yaml --profile backend-only up -d --wait --remove-orphans
```


## Integrationstests

Die Testsuite enthält zwei Integrationstests (IT), welche die Funktionen der VSDM Client und Server Simulationen prüfen
und somit deren Funktionsweise demonstrieren. Die Tests verwenden das Jupiter-Framework von junit 5. Testfälle:

* VsdmClientIT.java
* VsdmServerIT.java

Die Integrationstests können mit folgender Kommandozeile im Projekt-Root-Verzeichnis gestartet werden:

```
./mvnw -pl test/vsdm-testsuite/ -Dit.test="Vsdm*IT" -Dskip.inttests=false verify
```

## E2E-Tests

Die Testsuite beinhaltet drei E2E-Testfälle, welche die Abfrage der Versichertenstammdaten (VSD) vom Fachdienst VSDM 2.0
als Testziel haben. Zwei Testfälle behandeln den Normalfall, wenn der Fachdienst verfügbar ist und dem Primärsystem (PS)
antwortet. Der Fachdienst liefert die VSD aus, wenn sich das sogenannte Entity-Tag (E-Tag), das vom PS gesendet wird,
vom E-Tag des Fachdienstes unterscheidet. Liefert der Vergleich keinen Unterschied, sendet der Fachdienst keine VSD an
das PS. Testfälle:

* UC_VSDM2_RVSD_FROM_SERVER_WITH_UPDATE.feature (E-Tag ungleich)
* UC_VSDM2_RVSD_FROM_SERVER_WITHOUT_UPDATE.feature (E-Tag gleich)

Ein weiterer Testfall behandelt den Ausnahmefall, dass der Fachdienst nicht verfügbar ist oder dem PS mit einem Fehler
antwortet. In diesem Fall liest das PS die wichtigsten VSD von der eGK direkt. Testfall:

* UC_VSDM2_RVSD_FROM_EGK_CARD_VALID.feature

Die E2E-Tests können mit folgender Kommandozeile im Projekt-Root-Verzeichnis gestartet werden:

```
./mvnw -pl test/vsdm-testsuite/ verify -Dcucumber.filter.tags="@TYPE:E2E" -Dskip.inttests=false
```

## ERROR-Tests

Die Testsuite beinhaltet aktuell acht ERROR-Testfälle, welche bestimmte Fehlersituationen auslösen. Sieben davon
verwenden manipulierte Popp-Token; hierzu ist es erforderlich, dass der Popp-Token-Generator (kurz: PTG) gestartet ist.
Die folgenden Error-Codes werden getestet:

* 79010 - VSDSERVICE_INVALID_IK
* 79011 - VSDSERVICE_INVALID_KVNR
* 79012 - VSDSERVICE_UNKNOWN_IK
* 79013 - VSDSERVICE_UNKNOWN_KVNR
* 79014 - VSDSERVICE_MISSING_PATIENT_RECORD_VERSION
* 79015 - VSDSERVICE_INVALID_PROFILE_VERSION
* 79016 - VSDSERVICE_MISSING_PROFILE_VERSION

Der achte Testfall (`features/zeta/UC_VSDM2_RVSD_ERROR_FORBIDDEN.feature`) prüft keinen dieser Error-Codes, sondern
die Abweisung durch den ZETA-Guard (HTTP 403, "PoPP error: InvalidToken"). Er trägt ebenfalls `@TYPE:ERROR` und läuft
daher mit.

Die ERROR-Tests können mit folgender Kommandozeile im Projekt-Root-Verzeichnis gestartet werden:

```
./mvnw -pl test/vsdm-testsuite/ verify -Dcucumber.filter.tags="@TYPE:ERROR" -Dskip.inttests=false
```

## PERF-Tests

Die VSDM 2.0 Testsuite enthält aktuell vier Lasttests, welche die Antwortzeiten der VSDM 2.0 Server Simulation prüfen.
Hierbei werden die beiden Varianten Antwort HTTP Code 200 mit VSD und HTTP Code 304 ohne VSD sowie einzelne und
mehrfache Anfragen getestet. Die Antwortzeit des Servers darf in allen Fällen nicht größer als 1.000 msecs sein.
Testfälle:

* UC_VSDM2_RVSD_PERF_SINGLE_WITH_UPDATE.feature
* UC_VSDM2_RVSD_PERF_SINGLE_WITHOUT_UPDATE.feature
* UC_VSDM2_RVSD_PERF_MULTI_WITH_UPDATE.feature
* UC_VSDM2_RVSD_PERF_MULTI_WITHOUT_UPDATE.feature

Die Lasttests können mit folgender Kommandozeile im Projekt-Root-Verzeichnis gestartet werden:

```
./mvnw -pl test/vsdm-testsuite/ verify -Dcucumber.filter.tags="@TYPE:PERF" -Dskip.inttests=false
```

> [!NOTE]
> Die Lasttests erwarten eine geeignete, extern bereitgestellte Hintergrundlast. Wenn die Umgebungsvariable
> `SHOW_BACKGROUND_LOAD_DIALOG=true` gesetzt ist, wird die Ausführung pausiert und der Anwender zum Starten der
> Hintergrundlast aufgefordert. Damit wird die automatische zu einer halbautomatischen Testausführung.

### Konfiguration der Tiger-Tests (E2E, ERROR, PERF)

Die Konfiguration der Tiger-Tests ist in der Datei "tiger.conf" hinterlegt. Hier werden die eGK-, das SMC-B-Image
und der Parameter zur Steuerung der Dialoge für die Hintergrundlast definiert. Der Anwender kann auch eine eigene
Konfigurationsdatei, welche sich im Resource-Ordner befinden sollte, definieren. Die  eigene Datei muss sich jedoch 
strukturell an der Datei "tiger.conf" orientieren. Für eine Datei mit dem Pfad "src/test/resources/my-own-tiger.conf"
sähe der Parameter zur Angabe der Konfiguration dann wie folgt aus:

```
-Dconfig=src/test/resources/my-own-tiger.conf
```
