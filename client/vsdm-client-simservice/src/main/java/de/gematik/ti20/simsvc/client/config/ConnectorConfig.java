/*-
 * #%L
 * VSDM Client Simulator Service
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
package de.gematik.ti20.simsvc.client.config;

import de.gematik.liana.konnektor.Konnektor;
import java.io.IOException;
import java.io.UncheckedIOException;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Konnektor des vsdm-client (LIANA im Testhub): Basis-URL, Aufrufkontext und das Kartenterminal, an
 * dem eGK und SMC-B stecken.
 */
@Configuration
@ConfigurationProperties(prefix = "vsdm.connector")
@Getter
@Setter
public class ConnectorConfig {

  /**
   * Basis-URL des Konnektors; die Pfade der Dienste kommen aus connector.sds, Host und Port aus
   * dieser URL.
   */
  private String url;

  private String mandantId;
  private String clientSystemId;
  private String workplaceId;

  /** CtId des Kartenterminals für eGK und SMC-B. */
  private String cardTerminalId;

  /**
   * ICCSN der SMC-B für ZETA und PoPP-Mock (optional); gesetzt sucht der Client sie im ganzen
   * Aufrufkontext, sonst nimmt er die SMC-B am Kartenterminal {@link #cardTerminalId}.
   */
  private String smcbIccsn;

  /** Konnektor-Client von LIANA (konnektor-client); liest connector.sds beim ersten Aufruf. */
  @Bean
  public Konnektor konnektor() {
    if (url == null || url.isBlank()) {
      throw new IllegalArgumentException(
          "Konnektor-URL fehlt (vsdm.connector.url bzw. VSDM_CONNECTOR_URL)");
    }
    try {
      return Konnektor.builder()
          .url(url)
          .rewriteServiceEndpoints(true)
          .context(mandantId, clientSystemId, workplaceId, null)
          .build();
    } catch (final IOException e) {
      throw new UncheckedIOException("Konnektor-Client für " + url, e);
    }
  }
}
