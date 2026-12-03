/*-
 * #%L
 * VSDM 2.0 Testsuite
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
package de.gematik.ti20.vsdm.test.util;

import static de.gematik.test.tiger.common.config.TigerGlobalConfiguration.resolvePlaceholders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.gematik.liana.konnektor.Card;
import de.gematik.liana.konnektor.Certificates;
import de.gematik.liana.konnektor.Konnektor;
import de.gematik.liana.konnektor.Vsd;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Kartenterminal des Primärsystems in LIANA (Konnektor-Simulator). Karten steckt und zieht die
 * Suite über die Admin-API von LIANA; was gesteckt ist (CardHandle, KVNR, SMC-B-Identität), liest
 * sie wie der vsdm-client über die Konnektor-Schnittstelle (konnektor-client von LIANA).
 * Konfiguration aus {@code liana.*} (tiger/liana.yaml).
 *
 * <p>Kartenimages liegen in {@code src/test/resources} der vsdm-testsuite, LIANA sieht dieses
 * Verzeichnis unter {@code liana.cardImageRoot}.
 */
public class LianaTerminal {

  /** CardType einer eGK. */
  public static final String EGK = "EGK";

  /** CardType einer SMC-B. */
  public static final String SMC_B = "SMC-B";

  /**
   * SMC-B, die LIANA aus {@code infra/docker/backend/zeta/smcb-private/smcb_private.p12} erzeugt
   * (LIANA-220); indexiert unter dem Dateinamen ohne Endung.
   */
  public static final String SMCB_PRIVATE = "smcb_private";

  /** Identität einer SMC-B: Telematik-ID und Professions-OID aus der Admission von C.HCI.AUT. */
  public record SmcbIdentity(String telematikId, String professionOid) {}

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  private final String adminUrl;
  private final String terminalId;
  private final String cardImageRoot;
  private final Konnektor connector;
  private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

  public LianaTerminal(
      final String adminUrl,
      final String terminalId,
      final String cardImageRoot,
      final Konnektor connector) {
    this.adminUrl = adminUrl;
    this.terminalId = terminalId;
    this.cardImageRoot = cardImageRoot;
    this.connector = connector;
  }

  public static LianaTerminal fromTigerConfig() {
    return new LianaTerminal(
        resolvePlaceholders("${liana.adminUrl}"),
        resolvePlaceholders("${liana.cardTerminalId}"),
        resolvePlaceholders("${liana.cardImageRoot}"),
        konnektor());
  }

  private static Konnektor konnektor() {
    try {
      return Konnektor.builder()
          .url(resolvePlaceholders("${liana.connectorUrl}"))
          .rewriteServiceEndpoints(true)
          .context(
              resolvePlaceholders("${liana.context.mandantId}"),
              resolvePlaceholders("${liana.context.clientSystemId}"),
              resolvePlaceholders("${liana.context.workplaceId}"),
              null)
          .build();
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public String terminalId() {
    return terminalId;
  }

  /**
   * Steckt das Kartenimage {@code resource} (Pfad relativ zu {@code src/test/resources}, z. B.
   * {@code /data/cards/egkCardImage.xml}) in {@code slot}; eine gesteckte Karte wird ersetzt. Ein
   * Name ohne {@code /} wählt ein von LIANA indexiertes Image, z. B. {@value #SMCB_PRIVATE}.
   */
  public void insert(final String resource, final int slot) {
    final String image =
        resource.contains("/") ? cardImageRoot + "/" + resource.replaceFirst("^/+", "") : resource;
    final String body;
    try {
      body = MAPPER.writeValueAsString(MAPPER.createObjectNode().put("image", image));
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
    send(
        HttpRequest.newBuilder(slotUri(slot))
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(body))
            .build(),
        "Karte " + image + " in " + terminalId + "/" + slot + " stecken");
  }

  /** Zieht die Karte aus {@code slot}; ein leerer Slot ist kein Fehler. */
  public void remove(final int slot) {
    send(
        HttpRequest.newBuilder(slotUri(slot)).DELETE().build(),
        "Karte aus " + terminalId + "/" + slot + " ziehen");
  }

  /** {@code true}, wenn in {@code slot} keine Karte steckt. */
  public boolean isEmpty(final int slot) {
    final String body =
        send(
            HttpRequest.newBuilder(URI.create(adminUrl + "/admin/terminals/" + terminalId))
                .GET()
                .build(),
            "Terminal " + terminalId + " lesen");
    try {
      for (final JsonNode node : MAPPER.readTree(body).path("slots")) {
        if (node.path("slot").asInt() == slot) {
          return node.path("image").isNull() || node.path("image").isMissingNode();
        }
      }
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
    throw new AssertionError("Terminal " + terminalId + " hat keinen Slot " + slot);
  }

  /** Karte vom Typ {@code cardType} ({@link #EGK}, {@link #SMC_B}) in {@code slot}. */
  public Card card(final int slot, final String cardType) {
    return connector.cards().ofType(cardType).stream()
        .filter(card -> terminalId.equals(card.ctId()) && card.slot() == slot)
        .findFirst()
        .orElseThrow(
            () ->
                new AssertionError(
                    "Keine Karte vom Typ " + cardType + " in " + terminalId + "/" + slot));
  }

  /** Telematik-ID und Professions-OID der SMC-B aus ihrem C.HCI.AUT. */
  public SmcbIdentity smcbIdentity(final Card smcb) {
    final var certificate = connector.card(smcb).certificate("C.AUT").ecc().read();
    final var oids = Certificates.professionOids(certificate);
    return new SmcbIdentity(
        Certificates.telematikId(certificate)
            .orElseThrow(() -> new AssertionError("C.HCI.AUT ohne Telematik-ID")),
        oids.isEmpty() ? null : oids.get(0));
  }

  /**
   * ReadVSD der eGK ohne Onlineprüfung mit der SMC-B dieses Terminals, nach VerifyPin PIN.SMC; wie
   * der vsdm-client.
   */
  public Vsd readVsd(final Card egk) {
    final Card smcb =
        connector.cards().ofType(SMC_B).stream()
            .filter(card -> terminalId.equals(card.ctId()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("Keine SMC-B in " + terminalId + " für ReadVSD"));
    final var pin = connector.card(smcb).pin("PIN.SMC").verify();
    if (!pin.ok()) {
      throw new AssertionError("VerifyPin PIN.SMC: " + pin.result());
    }
    return connector.card(egk).readVsd(smcb.handle());
  }

  private URI slotUri(final int slot) {
    return URI.create(adminUrl + "/admin/terminals/" + terminalId + "/slots/" + slot);
  }

  private String send(final HttpRequest request, final String what) {
    final HttpResponse<String> response;
    try {
      response = http.send(request, HttpResponse.BodyHandlers.ofString());
    } catch (final IOException e) {
      throw new UncheckedIOException(what + ": " + e.getMessage(), e);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(what + ": unterbrochen", e);
    }
    if (response.statusCode() != 200) {
      throw new AssertionError(
          what + ": HTTP " + response.statusCode() + ", Antwort: " + response.body());
    }
    return response.body();
  }
}
