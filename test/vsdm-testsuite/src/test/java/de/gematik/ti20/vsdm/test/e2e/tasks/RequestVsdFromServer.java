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
package de.gematik.ti20.vsdm.test.e2e.tasks;

import static net.serenitybdd.screenplay.Tasks.instrumented;

import de.gematik.ti20.vsdm.test.e2e.abilities.CallVsdmClient;
import de.gematik.ti20.vsdm.test.e2e.models.EgkCardInfo;
import io.restassured.response.Response;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Task;

public class RequestVsdFromServer implements Task {

  private final String etag;
  private final String poppToken;
  private final boolean isFhirXml;
  private final String profileVersion;
  private final boolean skipPoppTokenHeader;

  public RequestVsdFromServer(
      String etag,
      String poppToken,
      boolean isFhirXml,
      String profileVersion,
      boolean skipPoppTokenHeader) {
    this.etag = etag;
    this.poppToken = poppToken;
    this.isFhirXml = isFhirXml;
    this.profileVersion = profileVersion;
    this.skipPoppTokenHeader = skipPoppTokenHeader;
  }

  /*
    ETag with "0" value:
    - VsdmClientSimulator is using If-None-Match "0" while requesting VSD from VsdmServerSimulator.
    - VsdmServerSimulator is always responding with return code 200 and with VsdmBundle.

    ETag with "string" value:
    - VsdmClientSimulator is using If-None-Match "string" while requesting VSD from VsdmServerSimulator.
    - VsdmServerSimulator is responding with return code 200 or 304 and with or without VsdmBundle.

    ETag with null value:
    - VsdmClientSimulator is reading ETag from its own cache if available.
    - If not available, request is sent without any If-None-Match header causing a server error.
    - Then, VsdmServerSimulator is responding with error code 428 and corresponding OperationOutcome.

    PoPP-Token with "string" value:
    - VsdmClientSimulator is using PoPP-Token "string" while requesting VSD from VsdmServerSimulator.

    PoPP-Token with null value:
    - VsdmClientSimulator is reading PoPP-Token from its own cache if available.
    - Or, VsdmClientSimulator is requesting new PoPP-Token from PoppServerMockService.
  */
  public static RequestVsdFromServer withEtagAndPoppToken(
      String etag, String poppToken, boolean isFhirXml, String profileVersion) {
    return instrumented(
        RequestVsdFromServer.class, etag, poppToken, isFhirXml, profileVersion, false);
  }

  public static RequestVsdFromServer withEtagAndNoPoppToken(
      String etag, boolean isFhirXml, String profileVersion) {
    return instrumented(RequestVsdFromServer.class, etag, null, isFhirXml, profileVersion, true);
  }

  @Override
  public <T extends Actor> void performAs(T actor) {

    var api = CallVsdmClient.as(actor);

    Integer egkSlot = actor.recall("egkSlot");
    EgkCardInfo egkCardInfo = actor.recall("egkCardInfo");

    var request =
        api.request()
            .queryParam("terminalId", "0")
            .queryParam("isFhirXml", isFhirXml)
            .queryParam("virtualCard", egkCardInfo.getCardImageName())
            .queryParam("egkSlotId", egkSlot)
            .queryParam("skipPoppTokenHeader", skipPoppTokenHeader);

    if (profileVersion != null) {
      request.queryParam("profileVersion", profileVersion);
    }

    if (etag != null) {
      request.header("If-None-Match", etag);
    }
    if (poppToken != null) {
      request.header("poppToken", poppToken);
    }

    Response response = request.get("/client/vsdm/vsd");
    actor.remember("lastResponse", response);
  }
}
