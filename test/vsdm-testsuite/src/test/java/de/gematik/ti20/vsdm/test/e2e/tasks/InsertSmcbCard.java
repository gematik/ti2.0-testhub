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

import de.gematik.liana.konnektor.Card;
import de.gematik.ti20.vsdm.test.e2e.abilities.UseLianaTerminal;
import de.gematik.ti20.vsdm.test.e2e.models.SmcbCardInfo;
import de.gematik.ti20.vsdm.test.util.LianaTerminal;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Task;

/**
 * Steckt eine SMC-B in das LIANA-Terminal des Primärsystems und merkt sich Slot, CardHandle,
 * Telematik-ID und Professions-OID (aus C.HCI.AUT).
 */
public class InsertSmcbCard implements Task {

  private final String cardImage;
  private final int slot;

  public InsertSmcbCard(String cardImage, int slot) {
    this.cardImage = cardImage;
    this.slot = slot;
  }

  public static InsertSmcbCard fromFileInSlot(String cardImage, int slot) {
    return instrumented(InsertSmcbCard.class, cardImage, slot);
  }

  @Override
  public <T extends Actor> void performAs(T actor) {
    var terminal = UseLianaTerminal.as(actor);

    terminal.insert(cardImage, slot);
    Card smcb = terminal.card(slot, LianaTerminal.SMC_B);
    var identity = terminal.smcbIdentity(smcb);

    actor.remember("smcbSlot", slot);
    actor.remember("smcbId", smcb.handle());
    actor.remember(
        "smcbCardInfo",
        new SmcbCardInfo(
            identity.telematikId(),
            identity.professionOid(),
            smcb.holderName(),
            null,
            smcb.type()));
  }
}
