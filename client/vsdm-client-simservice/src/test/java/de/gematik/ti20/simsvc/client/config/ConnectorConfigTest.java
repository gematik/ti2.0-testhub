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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.gematik.liana.konnektor.Context;
import org.junit.jupiter.api.Test;

class ConnectorConfigTest {

  @Test
  void connectorClientUsesConfiguredContext() {
    final ConnectorConfig config = new ConnectorConfig();
    config.setUrl("http://liana:8082");
    config.setMandantId("M1");
    config.setClientSystemId("C1");
    config.setWorkplaceId("W2");

    assertThat(config.konnektor().context()).isEqualTo(new Context("M1", "C1", "W2", null));
  }

  @Test
  void missingUrlNamesTheVariable() {
    final ConnectorConfig config = new ConnectorConfig();

    assertThatThrownBy(config::konnektor)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("VSDM_CONNECTOR_URL");
  }
}
