# LIANA als Konnektor im Testhub

LIANA ist ein Konnektor-Simulator. Im Testhub ist LIANA der Konnektor
- des popp-client für die eH-KT-Szenarien der PoPP-Testsuite (`communicationType` `contact-connector`), einschließlich der SMC-B für die ZETA-Anmeldung,
- des vsdm-client: KVNR der eGK über GetCards, IKNR sowie Vor- und Nachname über ReadVSD ohne Onlineprüfung, ZETA-Anmeldung mit der SMC-B über ReadCardCertificate, VerifyPin und ExternalAuthenticate. Er nutzt dafür den Konnektor-Client von LIANA (`de.gematik.liana:konnektor-client` von Maven Central, Version `version.liana.konnektor-client` im Root-POM). Den Karten-Mock card-terminal-client und die SMC-B-p12 des vsdm-client gibt es nicht mehr.

LIANA ist der Service `liana` in `infra/docker/compose-local.yaml` und läuft in den Profilen `full` und `ps-only`, also immer mit dem vsdm-client.

## Arbeitsplätze und Terminals

| Arbeitsplatz | Terminal | Slots beim Start | Nutzer |
|---|---|---|---|
| W1 | KT-01 | 1 eGK `EGK_80276883110000168584_gema5`, 2 SMC-B `smcb_private` (aus `smcb_private.p12`, LIANA-220) | popp-client (`CONTEXT_*`, Default M1/C1/W1) |
| W2 | KT-02 | 1 SMC-B `smcb_private` (ZETA-Identität des vsdm-client, aus `smcb_private.p12`), 2 leer | vsdm-client (`VSDM_CONNECTOR_*`, `VSDM_CARD_TERMINAL_ID`), vsdm- und zeta-testsuite (`tiger/liana.yaml`), popp-client mit `env-private/*/*-rise.env` (`CONTEXT_WORKPLACE_ID=W2`, `CARD_TERMINAL_ID=KT-02`, kein `CARD_TERMINAL_SLOT`: der filtert auch die SMC-B) |
| W2 | KT-03 | 1 Policy-SMC-B `…180834` | vsdm-client mit `VSDM_SMCB_ICCSN=80276883110000180834` (`env-private/*/*-policy.env`) |

Die Suites stecken die eGK (und je Szenario die SMC-B) über die Admin-API in KT-02, mit absolutem Pfad unter `/opt/liana/testhub-resources`. Getrennte Arbeitsplätze, damit popp-client die Karten der VSDM-Tests nicht sieht. W1 beschränkt `LIANA_INFOMODEL_WORKPLACES_0__TERMINALS=KT-01` am Service, weil `application.yaml` Listen nur je Index überlagert.

IKNR sowie Vor- und Nachname der eGK liefert GetCards nicht, und ReadCardCertificate auf die eGK lehnt der Konnektor ab (4090); vsdm-client und vsdm-testsuite lesen sie deshalb über ReadVSD ohne Onlineprüfung (LIANA-105).

Das Image kommt aus Docker Hub, [`gematik1/liana`](https://hub.docker.com/r/gematik1/liana), mit fester Version in `compose-local.yaml` (`LIANA_IMAGE`, derzeit `gematik1/liana:0.7.44`).

## Start

```bash
cd infra/docker
docker compose -f compose-local.yaml --profile full up -d --wait
```

Lokal gebautes Image (im LIANA-Repo `docker build -t liana:dev .`):

```bash
LIANA_IMAGE=liana:dev docker compose -f compose-local.yaml --profile full up -d --wait
```

`docker compose ps` zeigt `liana` als `healthy`, sobald `/connector.sds` antwortet; popp-client startet erst danach. Für die PoPP-Suite in der Stufe `local` zusätzlich `--env-file .env --env-file .env.popp-suite` (Issuer des lokalen popp-server, wie ihn die Suite erwartet).

Im LIANA-Repo fasst `tools/testhub/popp.sh up|test|zeta|abnahme|down` Start und Läufe zusammen.

## Control Center

Die Oberfläche von LIANA liegt auf dem Management-Port: **http://localhost:9090/** (`PORT_LIANA_ADMIN`). Sie zeigt Kartenterminals und Slots (Karten stecken und ziehen, Störungen setzen), das Systemprotokoll mit den Ereignissen der Läufe (`CARD/INSERTED`, `CARD/REMOVED`, …), Ereignis-Abos, Kartensitzungen, TLS/PKI und das Herstellerprofil; Änderungen erscheinen live. „Zurücksetzen“ stellt den Stand aus `application.yaml` her, wie `POST /admin/reset`.

## Weg der Konnektor-Aufrufe

popp-client spricht LIANA als `http://liana:8082` an (`CONNECTOR_END_POINT_URL`, Default in `backend/compose-popp-services.yaml`). Canopy löst `liana` auf den `docker-tiger-proxy` auf, dessen Route (`remoteTigerProxy/application.yaml`) reicht an `liana:8080` weiter. Damit steht der SOAP-Verkehr im Tiger-Log. `liana.kon-export.url` nennt dieselbe Adresse, damit `/connector.sds` die Endpunkte über den Proxy ausweist. Einen echten Konnektor setzt man über `CONNECTOR_END_POINT_URL` und `CONNECTOR_SECURE_*` (z. B. in `env-private/`).

Der vsdm-client nutzt denselben Weg mit eigenen Variablen (`VSDM_CONNECTOR_URL`, Default `http://liana:8080`; die Proxy-Route nimmt beide Ports an), damit die Konnektor-Einstellungen des popp-client für einen echten Konnektor nicht auf ihn durchschlagen. Aus `/connector.sds` übernimmt der Konnektor-Client nur den Pfad und setzt ihn auf die konfigurierte URL (`rewriteServiceEndpoints`), wie der popp-client. Die Suites sprechen LIANA deshalb direkt über `PORT_LIANA` an (`liana.connectorUrl`), ohne Tiger-Proxy.

## Ports

| Variable | Default | Container | Zweck | `tiger/ports.yaml` |
|---|---|---|---|---|
| `PORT_LIANA` | 8090 | 8080 | Konnektor-Schnittstelle (SDS, SOAP), direkt ohne Tiger-Proxy | `lianaPort` |
| `PORT_LIANA_TLS` | 8453 | 8443 | Konnektor-Schnittstelle über HTTPS, für ein Primärsystem auf dem Host (User Manual: Use LIANA as Konnektor, `ps-host.env`) | – |
| `PORT_LIANA_ADMIN` | 9090 | 9090 | Management-Port, HTTP und HTTPS auf einem Port: Control Center `/`, Admin-API `/admin` (z. B. `curl localhost:9090/admin/terminals/KT-01`), KMS des Herstellerprofils `/rest/mgmt`, CATS `/cats/{KT}` | `lianaAdminPort` |

Defaults in `infra/docker/.env`, überschreibbar wie die übrigen Ports (`PORT_LIANA_ADMIN=19090 docker compose …`).

## Dateien und Volumes

| Quelle | Ziel im Container | Zweck |
|---|---|---|
| `infra/docker/liana/application.yaml` | `/work/config/application.yaml` | Aufrufkontext M1/W1/C1, `KT-01` Slot 1 `EGK_80276883110000168584_gema5`, Slot 2 SMC-B `smcb_private`, gSMC-KT je KT (LIANA-28) |
| `test/vsdm-testsuite/src/test/resources/data/cards` | `/opt/liana/testhub-cards` | Kartenimages, u. a. abgelaufene eGK `egkCardImageInvalid.xml` und Policy-SMC-B `SMC_B_80276883110000180834_gema5_INVALID.xml` (KT-03) |
| `infra/docker/backend/zeta/smcb-private/smcb_private.p12` | `/opt/liana/smcb-private/smcb_private.p12` | gematik-Test-SMC-B (README: Acquire SMC-B Certificate); LIANA erzeugt daraus die SMC-B, Passwort `00` (LIANA-220) |
| `test/vsdm-testsuite/src/test/resources` | `/opt/liana/testhub-resources` | Kartenimages, die die Suites per Admin-API mit absolutem Pfad stecken (`liana.cardImageRoot`) |
| LIANA-Image | `/opt/liana/images`, `/opt/liana/images/gsmc-kt` | eigene Images und gSMC-KTs |

Weitere Variablen: `LIANA_TRACE_PUSH_URL` (Verkehr an einen Tiger-Proxy, z. B. den lokalen der Suite `http://host.docker.internal:6900`), `LIANA_TRACE_CHANNELS_KT` (Karten-APDUs im Tiger-Log, Default `false` aus `application.yaml`; `tiger-popp.yaml` parst sie mit `activateRbelParsingFor: sicct`), `LIANA_CARD_TERMINATE_SECURE_MESSAGING`, `LIANA_ENV_FILE` (Datei mit weiteren LIANA-Variablen, z. B. KT-01 über SICCT).

## Karten wechseln

Die Karte ist fest pro Lauf; eine andere Karte steckt man über die Admin-API (`PUT /admin/terminals/KT-01/slots/1` mit `{"image":"<Dateiname oder ICCSN>"}`) oder in `application.yaml` unter `liana.infrastructure.terminals` (LIANA-98).

## Docker 29

Unter Docker 29 lehnt Docker den Volume-Subpath-Mount auf `/etc/resolv.conf` ab (popp-client und die übrigen Clients starten nicht, „safe-mount … not a directory“). Das betrifft den Testhub generell, nicht LIANA; `liana` selbst nutzt den Docker-Resolver. `popp.sh` im LIANA-Repo ersetzt den Mount dann per Overlay (`tools/testhub/compose-docker29.yaml`) durch eine Datei mit der Canopy-IP.
