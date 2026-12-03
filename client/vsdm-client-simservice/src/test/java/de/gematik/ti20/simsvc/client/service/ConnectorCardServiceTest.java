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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.gematik.liana.konnektor.Authentication;
import de.gematik.liana.konnektor.Card;
import de.gematik.liana.konnektor.CardScope;
import de.gematik.liana.konnektor.Cards;
import de.gematik.liana.konnektor.CertificateScope;
import de.gematik.liana.konnektor.Konnektor;
import de.gematik.liana.konnektor.KonnektorException;
import de.gematik.liana.konnektor.PinResult;
import de.gematik.liana.konnektor.PinScope;
import de.gematik.liana.konnektor.Vsd;
import de.gematik.ti20.simsvc.client.card.AttachedCard;
import de.gematik.ti20.simsvc.client.card.EgkInfo;
import de.gematik.ti20.simsvc.client.config.ConnectorConfig;
import de.gematik.ti20.simsvc.client.exception.CardTerminalException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Gegen einen Konnektor-Client, dessen fachliche API die Antworten von LIANA nachstellt. */
class ConnectorCardServiceTest {

  private static final Card EGK =
      new Card(
          "egk-1",
          "EGK",
          "80276883110000168583",
          "KT-02",
          2,
          null,
          "Kriemhild Bruser",
          "X110639491",
          LocalDate.now().plusYears(1));
  private static final Card SMCB_KT02 =
      new Card("smcb-2", "SMC-B", "80276883110000168762", "KT-02", 1, null, "Praxis", null, null);
  private static final Card SMCB_KT03 =
      new Card("smcb-3", "SMC-B", "80276883110000180834", "KT-03", 1, null, "Policy", null, null);
  private static final Vsd VSD =
      new Vsd(
          xml(
              "<Versicherter><Person><Vorname>Kriemhild</Vorname><Nachname>Bruser</Nachname>"
                  + "</Person></Versicherter>"),
          xml(
              "<Versicherter><Versicherungsschutz><Kostentraeger>"
                  + "<Kostentraegerkennung>109500969</Kostentraegerkennung></Kostentraeger>"
                  + "</Versicherungsschutz></Versicherter>"),
          Optional.empty(),
          new Vsd.Status(false, LocalDateTime.parse("2025-04-07T10:01:58"), "5.2.0"));

  private Konnektor konnektor;
  private Cards cards;
  private final Map<String, CardScope> scopes = new HashMap<>();
  private ConnectorCardService service;

  @BeforeEach
  void setUp() {
    konnektor = mock(Konnektor.class);
    cards = mock(Cards.class);
    when(konnektor.cards()).thenReturn(cards);
    when(konnektor.card(any(String.class)))
        .thenAnswer(
            call -> scopes.computeIfAbsent(call.getArgument(0), h -> mock(CardScope.class)));
    service = service(null);
  }

  private ConnectorCardService service(final String smcbIccsn) {
    final ConnectorConfig config = new ConnectorConfig();
    config.setCardTerminalId("KT-02");
    config.setSmcbIccsn(smcbIccsn);
    return new ConnectorCardService(konnektor, config);
  }

  private static byte[] xml(final String body) {
    return ("<?xml version=\"1.0\" encoding=\"ISO-8859-15\"?>" + body)
        .getBytes(StandardCharsets.ISO_8859_1);
  }

  private static X509Certificate smcbCertificate() throws Exception {
    try (InputStream in =
        ConnectorCardServiceTest.class.getResourceAsStream("/smcb-c-hci-aut.der")) {
      return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
    }
  }

  private PinScope pin(final String handle, final PinResult result) {
    final PinScope pin = mock(PinScope.class);
    when(konnektor.card(handle).pin("PIN.SMC")).thenReturn(pin);
    when(pin.verify()).thenReturn(result);
    return pin;
  }

  private CertificateScope certificate(final String handle, final X509Certificate certificate) {
    final CertificateScope aut = mock(CertificateScope.class);
    final CertificateScope ecc = mock(CertificateScope.class);
    when(konnektor.card(handle).certificate("C.AUT")).thenReturn(aut);
    when(aut.ecc()).thenReturn(ecc);
    when(ecc.read()).thenReturn(certificate);
    return ecc;
  }

  @Test
  void attachedCardIsTheEgkInTheRequestedSlotOfTheConfiguredTerminal() {
    when(cards.ofType("EGK")).thenReturn(List.of(EGK));

    final AttachedCard card = service.getAttachedCard("0", 2);

    assertThat(card.getId()).isEqualTo("egk-1");
    assertThat(card.getCtId()).isEqualTo("KT-02");
    assertThat(card.getCardType()).isEqualTo("EGK");
    assertThat(card.getSlotId()).isEqualTo(2);
  }

  @Test
  void noEgkInSlotIsNotFound() {
    when(cards.ofType("EGK")).thenReturn(List.of(EGK));

    assertThatThrownBy(() -> service.getAttachedCard("0", 1))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void egkInOtherTerminalIsNotFound() {
    when(cards.ofType("EGK"))
        .thenReturn(
            List.of(new Card("egk-9", "EGK", null, "KT-01", 2, null, null, "X110639491", null)));

    assertThatThrownBy(() -> service.getAttachedCard("0", 2))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void connectorErrorOnGetCardsIsInternalServerError() {
    when(cards.ofType("EGK")).thenThrow(new KonnektorException("weg"));

    assertThatThrownBy(() -> service.getAttachedCard("0", 2))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @Test
  void egkInfoHasKvnrAndValidityFromGetCardsAndIknrAndNamesFromReadVsd() throws Exception {
    when(cards.ofType("EGK")).thenReturn(List.of(EGK));
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02));
    final PinScope pin = pin("smcb-2", new PinResult("OK", null));
    when(konnektor.card("egk-1").readVsd("smcb-2")).thenReturn(VSD);

    final EgkInfo info = service.getEgkInfo(new AttachedCard("egk-1", "KT-02", "EGK", 2));

    assertThat(info.getKvnr()).isEqualTo("X110639491");
    assertThat(info.getValid()).isTrue();
    assertThat(info.getIknr()).isEqualTo("109500969");
    assertThat(info.getFirstName()).isEqualTo("Kriemhild");
    assertThat(info.getLastName()).isEqualTo("Bruser");
    final var order = inOrder(pin, konnektor.card("egk-1"));
    order.verify(pin).verify();
    order.verify(konnektor.card("egk-1")).readVsd("smcb-2");
  }

  @Test
  void egkWithExpiredCertificateIsInvalid() throws Exception {
    final Card expired =
        new Card(
            "egk-1", "EGK", null, "KT-02", 2, null, null, "X110639491", LocalDate.of(2025, 4, 5));
    when(cards.ofType("EGK")).thenReturn(List.of(expired));
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02));
    pin("smcb-2", new PinResult("OK", null));
    when(konnektor.card("egk-1").readVsd("smcb-2")).thenReturn(VSD);

    final EgkInfo info = service.getEgkInfo(new AttachedCard("egk-1", "KT-02", "EGK", 2));

    assertThat(info.getValid()).isFalse();
  }

  @Test
  void egkInfoOfRemovedCardFails() {
    when(cards.ofType("EGK")).thenReturn(List.of());

    assertThatThrownBy(() -> service.getEgkInfo(new AttachedCard("egk-1", "KT-02", "EGK", 2)))
        .isInstanceOf(CardTerminalException.class)
        .hasMessageContaining("egk-1");
  }

  @Test
  void readVsdFaultIsCardTerminalException() {
    when(cards.ofType("EGK")).thenReturn(List.of(EGK));
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02));
    pin("smcb-2", new PinResult("OK", null));
    when(konnektor.card("egk-1").readVsd("smcb-2")).thenThrow(new KonnektorException("4089"));

    assertThatThrownBy(() -> service.getEgkInfo(new AttachedCard("egk-1", "KT-02", "EGK", 2)))
        .isInstanceOf(CardTerminalException.class)
        .hasMessageContaining("ReadVSD")
        .hasMessageContaining("4089");
  }

  @Test
  void smcbInfoFromAuthCertificateOfSmcbInConfiguredTerminal() throws Exception {
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT03, SMCB_KT02));
    certificate("smcb-2", smcbCertificate());

    final var info = service.getSmcbInfo();

    assertThat(info.getTelematikId()).isEqualTo("1-SMC-B-Testkarte--883110000168762");
    assertThat(info.getProfessionOid()).isEqualTo("1.2.276.0.76.4.50");
    verify(konnektor, never()).card("smcb-3");
  }

  @Test
  void withoutSmcbInConfiguredTerminalThereIsNoFallback() {
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT03));

    assertThatThrownBy(() -> service.getSmcbInfo())
        .isInstanceOf(CardTerminalException.class)
        .hasMessageContaining("keine SMC-B in KT-02");
  }

  @Test
  void smcbIccsnSelectsSmcbAnywhereInContext() throws Exception {
    final ConnectorCardService byIccsn = service("80276883110000180834");
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02, SMCB_KT03));
    certificate("smcb-3", smcbCertificate());

    byIccsn.getSmcbInfo();

    verify(konnektor, never()).card("smcb-2");
  }

  @Test
  void unknownSmcbIccsnNamesIt() {
    final ConnectorCardService byIccsn = service("80276883110000999999");
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02, SMCB_KT03));

    assertThatThrownBy(byIccsn::getSmcbInfo)
        .isInstanceOf(CardTerminalException.class)
        .hasMessageContaining("80276883110000999999");
  }

  @Test
  void blankSmcbIccsnMeansConfiguredTerminal() throws Exception {
    final ConnectorCardService blank = service("  ");
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT03, SMCB_KT02));
    certificate("smcb-2", smcbCertificate());

    blank.getSmcbInfo();

    verify(konnektor, never()).card("smcb-3");
  }

  @Test
  void readSmcbCertificateReturnsDer() throws Exception {
    final X509Certificate certificate = smcbCertificate();
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02));
    certificate("smcb-2", certificate);

    assertThat(service.readSmcbCertificate()).isEqualTo(certificate.getEncoded());
  }

  @Test
  void authenticateVerifiesPinBeforeExternalAuthenticate() throws Exception {
    final byte[] hash = new byte[32];
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02));
    final PinScope pin = pin("smcb-2", new PinResult("OK", null));
    final Authentication authentication = mock(Authentication.class);
    when(konnektor.card("smcb-2").authenticate(hash)).thenReturn(authentication);
    when(authentication.ecdsa()).thenReturn(new byte[] {0x30, 0x00});

    assertThat(service.authenticateWithSmcb(hash)).containsExactly(0x30, 0x00);

    final var order = inOrder(pin, authentication);
    order.verify(pin).verify();
    order.verify(authentication).ecdsa();
  }

  @Test
  void rejectedPinStopsBeforeExternalAuthenticate() {
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02));
    pin("smcb-2", new PinResult("REJECTED", 2));

    assertThatThrownBy(() -> service.authenticateWithSmcb(new byte[32]))
        .isInstanceOf(CardTerminalException.class)
        .hasMessageContaining("REJECTED")
        .hasMessageContaining("2");
    verify(konnektor.card("smcb-2"), never()).authenticate(any());
  }

  @Test
  void connectorFaultOnExternalAuthenticateIsCardTerminalException() {
    when(cards.ofType("SMC-B")).thenReturn(List.of(SMCB_KT02));
    pin("smcb-2", new PinResult("OK", null));
    when(konnektor.card("smcb-2").authenticate(any()))
        .thenThrow(new KonnektorException("4085 nicht verifiziert"));

    assertThatThrownBy(() -> service.authenticateWithSmcb(new byte[32]))
        .isInstanceOf(CardTerminalException.class)
        .hasMessageContaining("4085");
  }
}
