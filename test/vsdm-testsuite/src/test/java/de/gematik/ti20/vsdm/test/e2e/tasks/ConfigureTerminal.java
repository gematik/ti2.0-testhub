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

import de.gematik.ti20.vsdm.test.e2e.abilities.UseLianaTerminal;
import de.gematik.ti20.vsdm.test.util.LianaTerminal;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Task;

/**
 * Grundzustand des LIANA-Terminals des Primärsystems: Slot 1 mit der SMC-B zu smcb_private.p12 (so
 * startet LIANA), Slot 2 für die eGK leer. Der vsdm-client liest Karten über den Konnektor und
 * braucht keine eigene Terminal-Konfiguration mehr.
 */
public class ConfigureTerminal implements Task {

  static final int SMCB_SLOT = 1;
  static final int EGK_SLOT = 2;
  static final String DEFAULT_SMCB_IMAGE = LianaTerminal.SMCB_PRIVATE;

  public static ConfigureTerminal withDefaultConfig() {
    return instrumented(ConfigureTerminal.class);
  }

  @Override
  public <T extends Actor> void performAs(T actor) {
    var terminal = UseLianaTerminal.as(actor);

    terminal.remove(EGK_SLOT);
    if (terminal.isEmpty(SMCB_SLOT)) {
      terminal.insert(DEFAULT_SMCB_IMAGE, SMCB_SLOT);
    }

    actor.remember("terminalConfigured", true);
  }
}
