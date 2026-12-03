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
import de.gematik.liana.konnektor.Vsd;
import de.gematik.ti20.vsdm.test.e2e.abilities.UseLianaTerminal;
import de.gematik.ti20.vsdm.test.e2e.models.EgkCardInfo;
import de.gematik.ti20.vsdm.test.util.LianaTerminal;
import java.time.format.DateTimeFormatter;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Task;

/**
 * Steckt eine eGK in das LIANA-Terminal des Primärsystems und merkt sich Slot, CardHandle und die
 * Kartendaten, die der Konnektor herausgibt: KVNR aus GetCards, IKNR und Namen über ReadVSD.
 */
public class InsertEgkCard implements Task {

  private final String cardImageName;
  private final int slot;

  public InsertEgkCard(String cardImageName, int slot) {
    this.cardImageName = cardImageName;
    this.slot = slot;
  }

  public static InsertEgkCard fromFileInSlot(String cardImageName, int slot) {
    return instrumented(InsertEgkCard.class, cardImageName, slot);
  }

  @Override
  public <T extends Actor> void performAs(T actor) {
    var terminal = UseLianaTerminal.as(actor);

    terminal.insert(cardImageName, slot);
    Card egk = terminal.card(slot, LianaTerminal.EGK);
    Vsd vsd = terminal.readVsd(egk);

    actor.remember("egkSlot", slot);
    actor.remember("egkId", egk.handle());

    EgkCardInfo egkCardInfo =
        new EgkCardInfo(
            egk.kvnr(),
            vsd.vdValue("Kostentraegerkennung").orElse(null),
            egk.holderName(),
            vsd.pdValue("Vorname").orElse(null),
            vsd.pdValue("Nachname").orElse(null),
            null,
            null,
            egk.type(),
            egk.certificateExpiration() == null
                ? null
                : egk.certificateExpiration().format(DateTimeFormatter.BASIC_ISO_DATE),
            cardImageName);
    actor.remember("egkCardInfo", egkCardInfo);
  }
}
