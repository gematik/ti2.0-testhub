<img align="right" width="250" height="47" src="../../images/Gematik_Logo_Flag_With_Background.png"/><br/>

# ZETA Testsuite

## Einleitung

Die vorliegende ZETA-Testsuite beinhaltet verschiedene Integrations- und E2E-Tests, welche die Funktionen der
ZETA-Komponenten im TI 2.0 TestHub prüfen. Im Fokus stehen insbesondere der ZETA-Guard (PDP/PEP) sowie dessen
Zusammenspiel mit den PoPP- und VSDM-Simulatoren. Die Testfälle sind mittels Gherkin beschrieben und werden über das
Cucumber- und Serenity-Framework ausgeführt. Zur Visualisierung und Auswertung der HTTP-/WebSocket-Kommunikation kommt
zusätzlich das Tiger-Framework der gematik zum Einsatz.

Ein Schwerpunkt der ZETA-Testsuite liegt auf:

* der Prüfung von Autorisierungsentscheidungen des ZETA-Guards (PDP/PEP),
* der korrekten Transformation und Weitergabe von Header- und Token-Informationen an nachgelagerte Dienste,
* der End-to-End-Kommunikation über WebSockets zwischen ZETA-PEP und PoPP-Backend.

## Vorbedingungen

Die Tests der ZETA-Testsuite verwenden die simulierten Dienste des TI 2.0 TestHubs. Die benötigten Komponenten variieren
je nach Testtyp. Unser Vorschlag ist, alle Backend-Dienste gemeinsam zu staren.

Anschließend stehen u. a. folgende relevanten Endpunkte zur Verfügung (Standard-Setup des TestHubs):

* ZETA-PEP (PoPP): `http://localhost:2101` (für HTTP) bzw. `ws://localhost:2101` (für WebSocket)
* ZETA-PDP (PoPP): `http://localhost:2201`

## Testumgebung wählen

Die **Stufe** kommt aus dem zentralen Schalter **`env`** (`tiger/flags.yaml`) und gilt für alle
Produkte gleichermaßen — `local` (Default), `ru-dev`, `ru`, `tu`. Alle URLs
(PDP-Token-/DCR-/Nonce-/JWKS-Endpunkt, PEP, PoPP-Client, Smoke-Endpoints, `zeta_base_url`) werden
automatisch aus dem aktiven Umgebungs-Block in `tiger/zeta-environments.yaml` abgeleitet — es sind
**keine** URLs in Java-Klassen oder Feature-Dateien hardcodiert.

Bei ZETA ist die Übersteuerung **`zeta.env`** ein *vollständiger Blockname*, kein Stufenname: hier
kommen zwei Achsen zusammen — die Stufe **und** welcher der beiden ZETA-Guards gemeint ist
(`popp-zeta-*` oder `vsdm-zeta-*` im Docker-Stack).

Unterstützte Blöcke:

| Block            | Bedeutung                                                                   | Stufe   |
|------------------|-----------------------------------------------------------------------------|---------|
| `local`          | Lokaler Docker-Mock (PDP/Keycloak und PoPP-Server laufen lokal)                | `local` |
| `popp-rudev`     | Echter PoPP-Server `popp.dev.poppservice.de`                                   | RU-DEV  |
| `vsdm-tu-tk`     | VSDM 2.0 Fachdienst bei TK `vsdm-test.tk.de`                                   | TU      |
| `vsdm-ru-tk`     | VSDM 2.0 Fachdienst bei TK `vsdm-dev.tk.de`                                    | RU-DEV  |
| `vsdm-tu-arvato` | VSDM 2.0 Fachdienst bei Arvato `dienst.vsdd2.tu.service-ti.de`                  | TU      |
| `vsdm-ru-arvato` | VSDM 2.0 Fachdienst bei Arvato `dienst.vsdd2.ru.service-ti.de`                  | RU      |
| `vsdm-tu-aoks`   | VSDM 2.0 Fachdienst bei AOK Systems (AOKS) `vsdm-tu.apimisc.de`                 | TU      |
| `vsdm-ru-aoks`   | VSDM 2.0 Fachdienst bei AOK Systems (AOKS) `vsdm-ru.apimisc.de`                 | RU      |
| `custom`        | Ad-hoc-Ziel — setzt bewusst nur die Domain, siehe unten                       | –       |

`local` ist der einzige Block, der zugleich ein Stufenname ist — deshalb greift der Default
`env=local` bei ZETA ohne Zutun. Wer `-Denv=ru-dev` oder `-Denv=tu` setzt und die ZETA-Suite laufen
lässt, muss zusätzlich `-Dzeta.env=<blockname>` angeben; `PoPpConfig` bricht sonst mit einer Meldung
ab, die die verfügbaren Blöcke nennt.

Jeder Block konfiguriert im Normalfall nur die **Domain**; Realm-, Token-, DCR-, JWKS- und
Nonce-Pfad stehen als Defaults in `tiger/paths.yaml` (`zeta.paths.pdp.*`). Ein einzelnes Ziel
lässt sich auch ohne neuen Block anspringen:

```bash
./mvnw -pl test/zeta-testsuite clean verify -Dskip.inttests=false \
  -Dzeta.env=custom -Dzeta.server.domain=https://vsdm-test.tk.de
```

Der Block `custom` setzt bewusst nichts ausser der Domain, sodass Issuer, Audiences, PEP und
alle PDP-Endpunkte daraus abgeleitet werden. (Ohne `-Dzeta.env=custom` gewinnen die im
aktiven Block explizit gesetzten Werte — bei `local` z. B. der Ingress-Issuer.)

Umschalten (höchste Priorität zuerst):

```bash
# 1. System-Property beim Testlauf
./mvnw -pl test/zeta-testsuite clean verify -Dskip.inttests=false -Dzeta.env=vsdm-tu-tk

# 2. Umgebungsvariable
export ZETA_ENV=vsdm-tu-tk

# 3. Ohne zeta.env: die Stufe aus `env` (Default `local` in tiger/flags.yaml)
```

## Testausführung

Alle ZETA-Tests können über den gemeinsamen Tag `@PRODUKT:ZT_Cluster` ausgeführt werden, der in jeder Feature-Datei vorhanden
ist:

Vom Root-Verzeichnis (ti2.0-testhub/) aus:
```bash
./mvnw -pl test/zeta-testsuite clean verify -Dskip.inttests=false \
  -Dcucumber.filter.tags="@PRODUKT:ZT_Cluster and not @Ignore"
```

## Test-Kataloge (`zeta-test-catalogues`)

Die Jenkins-Pipeline `jenkinsfiles/Zeta-Tests.jenkinsfile` wählt die auszuführenden Tests über den Parameter
`Test Type`. Jeder Wert entspricht dem Dateinamen eines Katalogs in `zeta-test-catalogues/` (ohne `.yaml`):

| Test Type | Katalog | Auswahl |
|-----------|---------|---------|
| `regression-full` | `regression-full.yaml` | Tag-Filter `@PRODUKT:ZT_Cluster and not @Ignore` |
| `regression-policies` | `regression-policies.yaml` | Tag `@policy_updateability` |
| `vsdm-zulassung` | `vsdm-zulassung.yaml` | Liste von `@TCID:`-Tags (VSDM-Zulassung) |

Aufbau eines Katalogs (mindestens `tags` oder `tcids`, beide werden mit `or` kombiniert):

```yaml
tags:            # Cucumber-Tag-Ausdrücke
  - "@policy_updateability"
tcids:           # Test-Case-IDs, entsprechen @TCID:<ID> an den Szenarien
  - ZETA_CLIENT_REGISTRATION_MAIN
```

Einen neuen Katalog anlegen: YAML-Datei in `zeta-test-catalogues/` erstellen und den Dateinamen (ohne Endung) in der
`choices`-Liste von `Test Type` im Jenkinsfile ergänzen. Die Pipeline schreibt die gewählten TCIDs ins Konsolenlog.
Mit `Enable Polarion Upload` werden nur die ausgeführten Szenarien nach Polarion hochgeladen. Das Einlesen der
Kataloge (`readYaml`) benötigt das Jenkins-Plugin „Pipeline Utility Steps“.

Lokal entspricht dies dem Filter des jeweiligen Katalogs, z. B.:

```bash
./mvnw -pl test/zeta-testsuite clean verify -Dskip.inttests=false \
  -Dcucumber.filter.tags="@TCID:ZETA_CLIENT_REGISTRATION_MAIN or @TCID:ZETA_AUTH_HEADER_MISSING"
```

## Hardware-Tests (`features-hardware`)

Szenarien, die physische Geräte benötigen (z. B. einen echten Konnektor mit SMC-B), liegen im Verzeichnis
`src/test/resources/features-hardware/` und nicht in `src/test/resources/features/`. Sie sind mit `@hardware` und
`@Ignore` getaggt und werden bewusst weder in der CI-Pipeline ausgeführt noch von der Polarion-Synchronisation
(`polarion-parse`/`polarion-sync`) erfasst, da diese nur `features/` einliest.

Die jeweiligen Voraussetzungen und den Startbefehl beschreibt der Kommentar am Szenario, z. B. in
`smcb_authentisierung_konnektor.feature`. Ausführung (ohne `not @Ignore` im Filter):

```bash
./mvnw -pl test/zeta-testsuite clean verify -Dskip.inttests=false -Dcucumber.filter.tags="@hardware"
```

> Ob der Tiger-Treibergenerator dieses Verzeichnis einliest, ist nicht verifiziert. Wird das Szenario nicht
> gefunden, muss der Feature-Pfad für den Lauf explizit gesetzt werden.

## Testausführung gegen VSDM 2.0 anbieter


Die Datei `tiger/zeta-environments.yaml` enthält die Konfigurationen
für die Ausführung der ZETA-Tests gegen einen echten VSDM 2.0 Server in der RU-DEV/RU/TU Umgebung.
Die Testsuite kann mit dem Tag-Filter `@PRODUKT:VSDM_2_FD` gestartet werden, 
um nur die Tests auszuführen, die für die Kommunikation mit dem VSDM 2.0 Server relevant sind. 
Alle anderen Tests werden mit `not @local` ausgeschlossen, da sie nur gegen die lokale Testumgebung laufen. 
Der Tag `not @Ignore` schließt Tests aus, die aktuell nicht relevant sind oder noch nicht implementiert wurden.

Vor dem Starten der Tests muss der Docker Stack mit dem entsprechenden vsdm-client Konfiguration gestartet werden.

## Starten des VSDM-Clients für Tests gegen:

### TK-RU
```bash
docker compose -f ./infra/docker/compose-local.yaml \
  --env-file=./infra/docker/.env \
  --env-file=./infra/docker/env-private/tk/.tk-ru-rise.env \
  --profile full up -d --wait --remove-orphans
```

### TK-TU
```bash
docker compose -f ./infra/docker/compose-local.yaml \
  --env-file=./infra/docker/.env \
  --env-file=./infra/docker/env-private/tk/.tk-tu-rise.env \
  --profile full up -d --wait --remove-orphans
```

### Arvato-RU
```bash
docker compose -f ./infra/docker/compose-local.yaml \
  --env-file=./infra/docker/.env \
  --env-file=./infra/docker/env-private/arvato/.arvato-ru-rise.env \
  --profile full up -d --wait --remove-orphans
```

### Arvato-TU
```bash
docker compose -f ./infra/docker/compose-local.yaml \
  --env-file=./infra/docker/.env \
  --env-file=./infra/docker/env-private/arvato/.arvato-tu-rise.env \
  --profile full up -d --wait --remove-orphans
```

### AOKS-RU
```bash
docker compose -f ./infra/docker/compose-local.yaml \
  --env-file=./infra/docker/.env \
  --env-file=./infra/docker/env-private/aoks/.aoks-ru-rise.env \
  --profile full up -d --wait --remove-orphans
```

### AOKS-TU
```bash
docker compose -f ./infra/docker/compose-local.yaml \
  --env-file=./infra/docker/.env \
  --env-file=./infra/docker/env-private/aoks/.aoks-tu-rise.env \
  --profile full up -d --wait --remove-orphans
```

Die AOKS-Setups verwenden die bereits für die VSDM-Testsuite hinterlegten Docker-Umgebungsdateien
und eGK-Testdaten. Der PoPP-Client verbindet sich in der TU mit `popp.test.poppservice.de`,
in der RU mit `popp.ref.poppservice.de`. Weitere Varianten (PTG/Policy) beschreibt die
[AOKS-Anleitung der VSDM-Testsuite im internen GitLab](https://gitlab.prod.ccs.gematik.solutions/ti20/ti2.0-testhub/-/blob/main/test/vsdm-testsuite/doc/internal/HOWTO-AOKS.md).

## Testausführung gegen einen VSDM 2.0 Fachdienst
Vom Root-Verzeichnis (ti2.0-testhub/) aus, passend zum zuvor gestarteten Docker-Setup:

| Docker-Setup | `zeta.env` |
|--------------|------------|
| TK-RU        | `vsdm-ru-tk` |
| TK-TU        | `vsdm-tu-tk` |
| Arvato-RU    | `vsdm-ru-arvato` |
| Arvato-TU    | `vsdm-tu-arvato` |
| AOKS-RU      | `vsdm-ru-aoks` |
| AOKS-TU      | `vsdm-tu-aoks` |

Beispiel AOKS-TU:

```bash
./mvnw -pl test/zeta-testsuite clean verify \
  -Dskip.inttests=false \
  -Dcucumber.filter.tags="(@PRODUKT:VSDM_2_FD or @PRODUKT:Anb_FD_VSDM) and not @local and not @Ignore" \
  -Dzeta.env=vsdm-tu-aoks
```

Für AOKS-RU denselben Aufruf mit `-Dzeta.env=vsdm-ru-aoks` verwenden.

## Weiterführende Informationen

* TI 2.0 TestHub – Gesamtprojekt und Dokumentation (Root-README im Repository)
* VSDM 2.0 Testsuite (`test/vsdm-testsuite/README.md`) als Referenz für Aufbau, Ausführung und Lasttests
* Tiger-Framework: Traffic-Mitschnitt, RBel-UI und Proxy-Konfiguration

Jedes Feature-Verzeichnis enthält:
- `.feature`-Datei mit Gherkin-Szenarien
- `README.md` mit detaillierter Feature-spezifischer Dokumentation

Die Step-Implementierungen befinden sich in `src/test/java/de/gematik/zeta/steps/`.
