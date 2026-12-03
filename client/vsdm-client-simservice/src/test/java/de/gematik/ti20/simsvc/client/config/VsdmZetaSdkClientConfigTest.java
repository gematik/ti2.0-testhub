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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import de.gematik.ti20.simsvc.client.service.ConnectorCardService;
import de.gematik.zeta.sdk.authentication.SubjectTokenProvider;
import de.gematik.zeta.sdk.authentication.smcb.CustomSmcbTokenProvider;
import org.junit.jupiter.api.Test;

class VsdmZetaSdkClientConfigTest {

  @Test
  void tokenProviderUsesSmcbViaConnector() {
    final ConnectorCardService cards = mock(ConnectorCardService.class);

    final SubjectTokenProvider provider = VsdmZetaSdkClientConfig.getTokenProvider(cards);

    assertThat(provider).isInstanceOf(CustomSmcbTokenProvider.class);
    // Konnektor erst bei der Anmeldung, nicht beim Aufbau
    verifyNoInteractions(cards);
  }
}
