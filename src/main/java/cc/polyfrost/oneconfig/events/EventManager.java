/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.events;

import dev.southside.Southside;
import dev.southside.orbit.IEventBus;
import cc.polyfrost.oneconfig.events.event.ShutdownEvent;
import cc.polyfrost.oneconfig.events.event.InitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class EventManager {
   public static final EventManager INSTANCE = new EventManager();
   public static final Logger LOGGER = LogManager.getLogger("OneConfig/EventManager");
   public final IEventBus eventBus = Southside.INSTANCE.getEventBus();

   public void unregister(Object receiver) {
      this.eventBus.unsubscribe(receiver);
   }

   public IEventBus getEventBus() {
      return this.eventBus;
   }

   public void postInitEvent() {
      this.post(new InitializationEvent());
   }

   public void register(Object receiver) {
      this.eventBus.subscribe(receiver);
   }

   public EventManager() {
      this.eventBus.registerListenerObject(this);
   }

   public void post(Object event) {
      this.eventBus.dispatch(event);
   }

   public void postShutdownEvent() {
      this.post(new ShutdownEvent());
   }
}
