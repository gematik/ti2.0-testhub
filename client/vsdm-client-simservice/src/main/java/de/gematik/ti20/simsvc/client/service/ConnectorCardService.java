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

import de.gematik.liana.konnektor.Card;
import de.gematik.liana.konnektor.Certificates;
import de.gematik.liana.konnektor.Konnektor;
import de.gematik.liana.konnektor.KonnektorException;
import de.gematik.liana.konnektor.PinResult;
import de.gematik.liana.konnektor.Vsd;
import de.gematik.ti20.simsvc.client.card.AttachedCard;
import de.gematik.ti20.simsvc.client.card.EgkInfo;
import de.gematik.ti20.simsvc.client.card.SmcbInfo;
import de.gematik.ti20.simsvc.client.config.ConnectorConfig;
import de.gematik.ti20.simsvc.client.exception.CardTerminalException;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.time.LocalDate;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Karten am Kartenterminal des Konnektors über den Konnektor-Client von LIANA: eGK für die VSD,
 * SMC-B für PoPP-Mock und ZETA.
 */
@Slf4j
@Service
public class ConnectorCardService {

  static final String EGK = "EGK";
  static final String SMC_B = "SMC-B";
  static final String AUT = "C.AUT";
  static final String PIN_SMC = "PIN.SMC";

  private final Konnektor konnektor;
  private final String cardTerminalId;
  private final String smcbIccsn;

  public ConnectorCardService(final Konnektor konnektor, final ConnectorConfig config) {
    this.konnektor = konnektor;
    this.cardTerminalId = config.getCardTerminalId();
    this.smcbIccsn =
        config.getSmcbIccsn() == null || config.getSmcbIccsn().isBlank()
            ? null
            : config.getSmcbIccsn().strip();
  }

  /**
   * Die eGK in {@code slotId} des konfigurierten Kartenterminals. {@code terminalId} aus der API
   * bestimmt das Terminal nicht, das legt {@code vsdm.connector.card-terminal-id} fest.
   */
  public AttachedCard getAttachedCard(final String terminalId, final Integer slotId) {
    log.debug(
        "Getting eGK for terminal ID {} (using {}), slot ID {}",
        terminalId,
        cardTerminalId,
        slotId);
    final List<Card> cards;
    try {
      cards = inTerminal(EGK);
    } catch (final KonnektorException e) {
      log.error("GetCards for terminal {} failed", cardTerminalId, e);
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
    }
    final Card card =
        cards.stream()
            .filter(c -> slotId != null && c.slot() == slotId)
            .findFirst()
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No card found in slot " + slotId + " of " + cardTerminalId));
    log.debug("Using card with handle {}", card.handle());
    return new AttachedCard(card.handle(), card.ctId(), card.type(), card.slot());
  }

  /**
   * KVNR und Gültigkeit der eGK aus GetCards, IKNR (Kostenträgerkennung der VD) sowie Vor- und
   * Nachname (PD) über ReadVSD ohne Onlineprüfung mit der freigeschalteten SMC-B. Gültig ist die
   * eGK bis einschließlich zum Ablauftag des AUT-Zertifikats.
   */
  public EgkInfo getEgkInfo(final AttachedCard attachedCard) throws CardTerminalException {
    final Card card =
        cards(EGK).stream()
            .filter(c -> c.handle().equals(attachedCard.getId()))
            .findFirst()
            .orElseThrow(
                () ->
                    new CardTerminalException(
                        "eGK " + attachedCard.getId() + " steckt nicht mehr"));
    final LocalDate expiration = card.certificateExpiration();
    final boolean valid = expiration != null && !expiration.isBefore(LocalDate.now());
    final String smcb = unlockedSmcb();
    final Vsd vsd;
    try {
      vsd = konnektor.card(card.handle()).readVsd(smcb);
    } catch (final KonnektorException e) {
      throw new CardTerminalException("ReadVSD der eGK: " + e.getMessage(), e);
    }
    return new EgkInfo(
        card.kvnr(),
        vsd.vdValue("Kostentraegerkennung").orElse(null),
        vsd.pdValue("Vorname").orElse(null),
        vsd.pdValue("Nachname").orElse(null),
        Boolean.toString(valid));
  }

  /** Telematik-ID und Professions-OID aus C.HCI.AUT der SMC-B. */
  public SmcbInfo getSmcbInfo() throws CardTerminalException {
    final X509Certificate certificate = smcbCertificate();
    final String telematikId =
        Certificates.telematikId(certificate)
            .orElseThrow(() -> new CardTerminalException("C.HCI.AUT ohne Telematik-ID"));
    final List<String> oids = Certificates.professionOids(certificate);
    return new SmcbInfo(telematikId, oids.isEmpty() ? null : oids.get(0));
  }

  /** C.HCI.AUT der SMC-B (ECC) als DER, für die ZETA-Anmeldung. */
  public byte[] readSmcbCertificate() throws CardTerminalException {
    try {
      return smcbCertificate().getEncoded();
    } catch (final CertificateEncodingException e) {
      throw new CardTerminalException("C.HCI.AUT nicht kodierbar: " + e.getMessage(), e);
    }
  }

  /**
   * Signiert {@code hash} mit PrK.HCI.AUT der SMC-B (ExternalAuthenticate, ECDSA), nachdem PIN.SMC
   * verifiziert ist; liefert die Signatur als DER.
   */
  public byte[] authenticateWithSmcb(final byte[] hash) throws CardTerminalException {
    final String handle = unlockedSmcb();
    try {
      return konnektor.card(handle).authenticate(hash).ecdsa();
    } catch (final KonnektorException e) {
      throw new CardTerminalException("ExternalAuthenticate mit der SMC-B: " + e.getMessage(), e);
    }
  }

  private X509Certificate smcbCertificate() throws CardTerminalException {
    final Card smcb = smcb();
    try {
      return konnektor.card(smcb.handle()).certificate(AUT).ecc().read();
    } catch (final KonnektorException e) {
      throw new CardTerminalException("C.HCI.AUT nicht lesbar: " + e.getMessage(), e);
    }
  }

  /** CardHandle der SMC-B nach VerifyPin PIN.SMC. */
  private String unlockedSmcb() throws CardTerminalException {
    final String handle = smcb().handle();
    final PinResult pin;
    try {
      pin = konnektor.card(handle).pin(PIN_SMC).verify();
    } catch (final KonnektorException e) {
      throw new CardTerminalException("VerifyPin " + PIN_SMC + ": " + e.getMessage(), e);
    }
    if (!pin.ok()) {
      throw new CardTerminalException(
          "VerifyPin "
              + PIN_SMC
              + ": "
              + pin.result()
              + ", verbleibende Versuche "
              + pin.leftTries());
    }
    return handle;
  }

  /**
   * Die SMC-B für ZETA und PoPP-Mock, ohne Rückfall auf eine beliebige: mit {@code smcb-iccsn} die
   * SMC-B mit dieser ICCSN im Aufrufkontext, sonst die am Kartenterminal {@code card-terminal-id}.
   * Bei jedem Aufruf neu ermittelt, denn der Konnektor vergibt bei jedem Stecken einen neuen
   * Handle.
   */
  private Card smcb() throws CardTerminalException {
    if (smcbIccsn != null) {
      return cards(SMC_B).stream()
          .filter(c -> smcbIccsn.equals(c.iccsn()))
          .findFirst()
          .orElseThrow(
              () ->
                  new CardTerminalException(
                      "keine SMC-B mit ICCSN " + smcbIccsn + " im Aufrufkontext"));
    }
    return cards(SMC_B).stream()
        .filter(c -> cardTerminalId.equals(c.ctId()))
        .findFirst()
        .orElseThrow(() -> new CardTerminalException("keine SMC-B in " + cardTerminalId));
  }

  private List<Card> inTerminal(final String cardType) {
    return konnektor.cards().ofType(cardType).stream()
        .filter(c -> cardTerminalId.equals(c.ctId()))
        .toList();
  }

  private List<Card> cards(final String cardType) throws CardTerminalException {
    try {
      return konnektor.cards().ofType(cardType);
    } catch (final KonnektorException e) {
      throw new CardTerminalException("GetCards fehlgeschlagen: " + e.getMessage(), e);
    }
  }
}
