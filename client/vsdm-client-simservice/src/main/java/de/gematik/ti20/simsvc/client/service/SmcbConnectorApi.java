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

import de.gematik.ti20.simsvc.client.exception.CardTerminalException;
import de.gematik.zeta.sdk.authentication.smcb.CustomConnectorApi;
import java.util.Base64;
import kotlin.coroutines.Continuation;

/**
 * SMC-B für die ZETA-Anmeldung über den Konnektor ({@code CustomSmcbTokenProvider} des ZETA-SDK):
 * Zertifikat per ReadCardCertificate, Signatur per VerifyPin und ExternalAuthenticate.
 *
 * <p>Die Methoden sind im SDK Kotlin-{@code suspend}; sie liefern ihr Ergebnis hier sofort, ohne
 * die Continuation zu benutzen.
 */
public class SmcbConnectorApi implements CustomConnectorApi {

  private final ConnectorCardService cards;

  public SmcbConnectorApi(final ConnectorCardService cards) {
    this.cards = cards;
  }

  /** C.HCI.AUT (ECC) der SMC-B als DER. */
  @Override
  public Object readCertificate(final Continuation<? super byte[]> continuation) {
    try {
      return cards.readSmcbCertificate();
    } catch (final CardTerminalException e) {
      throw new IllegalStateException(e.getMessage(), e);
    }
  }

  /**
   * {@code hash} ist der Base64-kodierte SHA-256-Hash der Signatureingabe (mit oder ohne Padding);
   * zurück geht die ECDSA-Signatur als DER, die das SDK in das JWS-Format umsetzt.
   */
  @Override
  public Object externalAuthenticate(
      final String hash, final Continuation<? super byte[]> continuation) {
    final byte[] digest = decode(hash);
    try {
      return cards.authenticateWithSmcb(digest);
    } catch (final CardTerminalException e) {
      throw new IllegalStateException(e.getMessage(), e);
    }
  }

  static byte[] decode(final String base64) {
    final String value = base64.strip();
    return value.indexOf('-') >= 0 || value.indexOf('_') >= 0
        ? Base64.getUrlDecoder().decode(value)
        : Base64.getDecoder().decode(value);
  }
}
