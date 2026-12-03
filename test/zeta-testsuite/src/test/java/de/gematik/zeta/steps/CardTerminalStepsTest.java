/*-
 * #%L
 * ZeTA Testsuite
 * %%
 * Copyright (C) 2026 gematik GmbH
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class CardTerminalStepsTest {

  private static final String SLOT_URL =
      "http://docker.internal:29090/admin/terminals/KT-02/slots/";

  @Test
  void insertsCardImagesViaLianaAdminApiOnConfiguredDockerHost() {
    var steps = new CardTerminalSteps();
    var restTemplate = (RestTemplate) ReflectionTestUtils.getField(steps, "restTemplate");
    var server = MockRestServiceServer.createServer(restTemplate);
    server
        .expect(requestTo(SLOT_URL + "1"))
        .andExpect(method(HttpMethod.PUT))
        .andExpect(content().json("{\"image\":\"smcb_private\"}"))
        .andRespond(withSuccess());
    server
        .expect(requestTo(SLOT_URL + "2"))
        .andExpect(method(HttpMethod.PUT))
        .andExpect(
            content().json("{\"image\":\"/opt/liana/testhub-resources/data/cards/egk.xml\"}"))
        .andRespond(withSuccess());

    try (var configuration = mockStatic(TigerGlobalConfiguration.class)) {
      configuration
          .when(() -> TigerGlobalConfiguration.resolvePlaceholders(anyString()))
          .thenAnswer(
              call ->
                  call.<String>getArgument(0)
                      .replace(
                          "${liana.adminUrl}/admin/terminals/${liana.cardTerminalId}",
                          "http://docker.internal:29090/admin/terminals/KT-02")
                      .replace("${liana.cardImageRoot}", "/opt/liana/testhub-resources"));

      steps.loadCardInSlot("smcb_private", 1);
      steps.loadCardInSlot("test/vsdm-testsuite/src/test/resources/data/cards/egk.xml", 2);

      server.verify();
    }
  }

  @Test
  void rejectsImagesOutsideTheCardImageRoot() {
    assertThatThrownBy(() -> CardTerminalSteps.lianaImagePath("infra/docker/card.xml"))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining(CardTerminalSteps.CARD_IMAGE_DIR);
  }

  @Test
  void passesIndexedImageNamesThrough() {
    assertThat(CardTerminalSteps.lianaImagePath("smcb_private")).isEqualTo("smcb_private");
  }
}
