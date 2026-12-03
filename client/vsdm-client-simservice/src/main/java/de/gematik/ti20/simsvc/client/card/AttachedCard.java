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
package de.gematik.ti20.simsvc.client.card;

/**
 * A card plugged into a card terminal of the Konnektor, as reported by GetCards: the card handle
 * identifies the card until it is removed.
 */
public class AttachedCard {

  private final String id;
  private final String ctId;
  private final String cardType;
  private final Integer slotId;

  /**
   * @param id the card handle
   * @param ctId the card terminal (CtId)
   * @param cardType the card type, e.g. EGK or SMC-B
   * @param slotId the slot in the card terminal
   */
  public AttachedCard(
      final String id, final String ctId, final String cardType, final Integer slotId) {
    this.id = id;
    this.ctId = ctId;
    this.cardType = cardType;
    this.slotId = slotId;
  }

  /**
   * Returns the card handle of this card.
   *
   * @return the card handle
   */
  public String getId() {
    return id;
  }

  public Integer getSlotId() {
    return slotId;
  }

  public String getCtId() {
    return ctId;
  }

  public String getCardType() {
    return cardType;
  }
}
