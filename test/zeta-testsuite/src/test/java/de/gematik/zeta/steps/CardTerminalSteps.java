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
package de.gematik.zeta.steps;

import static org.assertj.core.api.Assertions.assertThat;

import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import io.cucumber.java.de.Gegebensei;
import io.cucumber.java.en.Given;
import java.nio.file.Path;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

/**
 * Cucumber steps for provisioning card images (eGK, SMC-B) in LIANA, the Konnektor simulator the
 * VSDM client reads its cards from. Cards are inserted into the terminal {@code
 * ${liana.cardTerminalId}} via the LIANA admin API; LIANA reads the image from its container path
 * {@code ${liana.cardImageRoot}}, which mirrors {@value #CARD_IMAGE_DIR}.
 */
@Slf4j
public class CardTerminalSteps {

  /** Directory (relative to {@code tiger.rootFolder}) that LIANA mounts as card image root. */
  static final String CARD_IMAGE_DIR = "test/vsdm-testsuite/src/test/resources";

  private final RestTemplate restTemplate = new RestTemplate();

  @Gegebensei("die Karte {string} ist in Slot {int} des Kartenterminals geladen")
  @Given("card {string} is loaded in slot {int} of the card terminal")
  public void loadCardInSlot(String cardImagePath, int slotId) {
    String slotUrl =
        TigerGlobalConfiguration.resolvePlaceholders(
            "${liana.adminUrl}/admin/terminals/${liana.cardTerminalId}/slots/" + slotId);
    String image = lianaImagePath(cardImagePath);

    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    HttpEntity<String> request = new HttpEntity<>("{\"image\":\"%s\"}".formatted(image), headers);

    log.info("Inserting card image '{}' into slot {} at {}", image, slotId, slotUrl);
    ResponseEntity<String> response =
        restTemplate.exchange(slotUrl, HttpMethod.PUT, request, String.class);

    assertThat(response.getStatusCode().is2xxSuccessful())
        .as(
            "Card image '%s' should be inserted into slot %d (status=%s, body=%s)",
            image, slotId, response.getStatusCode(), response.getBody())
        .isTrue();
    log.info("Card inserted in slot {} (status={})", slotId, response.getStatusCode());
  }

  /**
   * Maps a card image path relative to the project root onto LIANA's container path. Only images
   * below {@value #CARD_IMAGE_DIR} are visible to LIANA. A name without {@code /} selects an image
   * LIANA has indexed itself, e.g. {@code smcb_private} (generated from {@code smcb_private.p12},
   * LIANA-220).
   */
  static String lianaImagePath(String cardImagePath) {
    if (!cardImagePath.contains("/")) {
      return cardImagePath;
    }
    Path relative = Path.of(cardImagePath).normalize();
    Path root = Path.of(CARD_IMAGE_DIR);
    if (!relative.startsWith(root) || relative.equals(root)) {
      throw new AssertionError(
          "Card image '%s' is not below %s; LIANA only sees images from there"
              .formatted(cardImagePath, CARD_IMAGE_DIR));
    }
    String imageRoot = TigerGlobalConfiguration.resolvePlaceholders("${liana.cardImageRoot}");
    return imageRoot + "/" + root.relativize(relative).toString().replace('\\', '/');
  }
}
