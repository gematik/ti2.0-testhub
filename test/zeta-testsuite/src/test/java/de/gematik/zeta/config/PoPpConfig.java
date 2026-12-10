/*-
 * #%L
 * ZeTA Testsuite
 * %%
 * Copyright (C) 2025 - 2026 gematik GmbH
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * *******
 *
 * For additional notes and disclaimer from gematik and in case of changes
 * by gematik, find details in the "Readme" file.
 * #L%
 */
package de.gematik.zeta.config;

import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;

/**
 * Typisierter Zugriff auf die PDP-Konfiguration der Java-Testschritte.
 *
 * <p>Die Klasse hält selbst KEINE URLs vor. Sie liest ausschließlich die in {@code
 * tiger/zeta-environments.yaml} definierten Schlüssel ({@code zeta.server.*}), die dort wiederum
 * aus dem aktiven Umgebungs-Block abgeleitet werden. Welche Umgebung aktiv ist, wird damit an genau
 * einer Stelle gesteuert und gilt für alle Konsumenten gleichermaßen.
 *
 * <p>Die Stufe kommt aus dem zentralen Schalter {@code env}, der für alle Produkte gilt. Bei ZETA
 * übersteuert {@code zeta.env} mit einem vollständigen Blocknamen, weil hier zwei Achsen
 * zusammenkommen: die Stufe UND welcher der beiden ZETA-Guards gemeint ist:
 *
 * <pre>
 *   -Denv=local             (Stufe, Default — trifft den Block `local`)
 *   -Dzeta.env=vsdm-tu      (System-Property, übersteuert nur ZETA)
 *   export ZETA_ENV=vsdm-tu (Umgebungsvariable)
 * </pre>
 *
 * <p>Alle Getter lösen die Werte <b>lazy</b> auf, damit der Schalter auch dann greift, wenn die
 * Tiger-Konfiguration erst nach dem Laden dieser Klasse initialisiert wird.
 */
public final class PoPpConfig {

  private PoPpConfig() {
    throw new UnsupportedOperationException("PoPpConfig ist eine Utility-Klasse");
  }

  // ======= PDP / Keycloak =======

  /** Token-Endpoint für den Token Exchange. */
  public static String tokenUrl() {
    return resolve("zeta.server.pdp.tokenUrl");
  }

  /** Dynamic-Client-Registration-Endpoint. */
  public static String dcrUrl() {
    return resolve("zeta.server.pdp.dcrUrl");
  }

  /** Audience für das SMC-B-Subject-Token. */
  public static String smcbAudience() {
    return resolve("zeta.server.pdp.smcbAudience");
  }

  /**
   * Audience für das {@code client_assertion}-JWT (Client-Authentifizierung). Muss den von Keycloak
   * veröffentlichten Frontend-Token-Endpoint (abgeleitet aus {@code KC_HOSTNAME}) enthalten, nicht
   * die tatsächliche Request-URL — sonst lehnt Keycloak mit {@code invalid_client} / "Invalid token
   * audience" ab.
   */
  public static String clientAssertionAudience() {
    return resolve("zeta.server.pdp.clientAssertionAud");
  }

  // ======= Helper =======

  /**
   * Liest einen Tiger-Konfigurationswert und löst dabei verschachtelte Platzhalter auf. Tiger
   * berücksichtigt automatisch System-Properties und Umgebungsvariablen, sodass hier kein eigener
   * Fallback nötig ist.
   */
  private static String resolve(String key) {
    String value = TigerGlobalConfiguration.readString(key);
    if (value == null || value.isBlank()) {
      throw new IllegalStateException(
          "PoPpConfig: Konfigurationsschlüssel '"
              + key
              + "' ist nicht gesetzt. Prüfe tiger/zeta-environments.yaml, env und zeta.env.");
    }
    // Tiger laesst einen Platzhalter, dessen Block es nicht gibt, still als Literal stehen,
    // statt zu scheitern. Genau das passiert bei einer Stufe ohne ZETA-Block (z.B. -Denv=tu
    // ohne -Dzeta.env) und wuerde sonst erst als unverstaendlicher HTTP-Fehler auffallen.
    if (value.contains("${")) {
      throw new IllegalStateException(
          "PoPpConfig: '"
              + key
              + "' liess sich nicht aufloesen und ergab '"
              + value
              + "'. Fuer "
              + activeEnvDescription()
              + " gibt es keinen ZETA-Block. Verfuegbar sind: local, popp-rudev, vsdm-tu-tk,"
              + " vsdm-ru-tk, vsdm-tu-arvato, vsdm-ru-arvato, vsdm-tu-aoks, vsdm-ru-aoks,"
              + " custom — waehle einen davon mit -Dzeta.env=<blockname>.");
    }
    return value;
  }

  /** Beschreibt den gesuchten Block für die Fehlermeldung. */
  private static String activeEnvDescription() {
    // readString(key) wirft, wenn der Schluessel fehlt — und `zeta.env` fehlt im Normalfall,
    // weil die Stufe dann aus `env` kommt. Deshalb hier die Variante mit Default.
    String zetaEnv = TigerGlobalConfiguration.readString("zeta.env", "");
    return zetaEnv.isBlank()
        ? "env=" + TigerGlobalConfiguration.readString("env", "<nicht gesetzt>")
        : "zeta.env=" + zetaEnv;
  }
}
