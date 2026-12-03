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
package de.gematik.ti20.simsvc.client.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.gematik.ti20.simsvc.client.exception.CardTerminalException;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class SmcbConnectorApiTest {

  private final ConnectorCardService cards = mock(ConnectorCardService.class);
  private final SmcbConnectorApi api = new SmcbConnectorApi(cards);

  private static byte[] hash() {
    final byte[] hash = new byte[32];
    for (int i = 0; i < hash.length; i++) {
      hash[i] = (byte) (0xF0 + i);
    }
    return hash;
  }

  @Test
  void readCertificateReturnsDerOfSmcb() throws Exception {
    when(cards.readSmcbCertificate()).thenReturn(new byte[] {0x30, 0x01});

    assertThat(api.readCertificate(null)).isEqualTo(new byte[] {0x30, 0x01});
  }

  @Test
  void externalAuthenticateDecodesBase64HashWithPadding() throws Exception {
    final byte[] hash = hash();
    when(cards.authenticateWithSmcb(hash)).thenReturn(new byte[] {0x30});

    final Object signature =
        api.externalAuthenticate(Base64.getEncoder().encodeToString(hash), null);

    assertThat(signature).isEqualTo(new byte[] {0x30});
    verify(cards).authenticateWithSmcb(hash);
  }

  @Test
  void externalAuthenticateAcceptsMissingPaddingAndUrlAlphabet() throws Exception {
    final byte[] hash = hash();
    when(cards.authenticateWithSmcb(hash)).thenReturn(new byte[] {0x30});

    api.externalAuthenticate(Base64.getEncoder().withoutPadding().encodeToString(hash), null);
    api.externalAuthenticate(Base64.getUrlEncoder().withoutPadding().encodeToString(hash), null);

    verify(cards, org.mockito.Mockito.times(2)).authenticateWithSmcb(hash);
  }

  @Test
  void cardErrorsSurfaceAsIllegalState() throws Exception {
    when(cards.readSmcbCertificate()).thenThrow(new CardTerminalException("keine SMC-B in KT-02"));

    assertThatThrownBy(() -> api.readCertificate(null))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("keine SMC-B in KT-02");
  }
}
