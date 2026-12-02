package com.xxsx.earth.xuanxue;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public record CultivationActionPayload(CultivationActionPayload.Action action, int focusId) implements CustomPacketPayload {
   public static final int STOP_RIDING = -1;
   public static final int OPEN_PANEL = -2;
   public static final int PRACTICE = -3;
   public static final int REFRESH_STATUS = -4;
   public static final int ACTIVATE_SKILL = -5;
   public static final int BREAKTHROUGH = -6;
   public static final int UNLOCK_TECHNIQUE = -7;
   public static final Type<CultivationActionPayload> TYPE = new Type<>(XuanhuanEarth.id("cultivation_action"));
   public static final StreamCodec<RegistryFriendlyByteBuf, CultivationActionPayload> CODEC = StreamCodec.composite(
      ByteBufCodecs.VAR_INT.cast(),
      payload -> payload.action().id(),
      ByteBufCodecs.VAR_INT.cast(),
      CultivationActionPayload::focusId,
      (actionId, focusId) -> new CultivationActionPayload(CultivationActionPayload.Action.byId(actionId), focusId)
   );

   public CultivationActionPayload(int legacyValue) {
      this(
         legacyValue >= 0 ? CultivationActionPayload.Action.SELECT_FOCUS : CultivationActionPayload.Action.byId(legacyValue),
         legacyValue >= 0 ? legacyValue : 0
      );
   }

   public static CultivationActionPayload unlockTechnique(int focusId) {
      return new CultivationActionPayload(CultivationActionPayload.Action.UNLOCK_TECHNIQUE, focusId);
   }

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static enum Action {
      SELECT_FOCUS(0),
      STOP_RIDING(-1),
      OPEN_PANEL(-2),
      PRACTICE(-3),
      REFRESH_STATUS(-4),
      ACTIVATE_SKILL(-5),
      BREAKTHROUGH(-6),
      UNLOCK_TECHNIQUE(-7);

      private final int id;

      private Action(int id) {
         this.id = id;
      }

      public int id() {
         return this.id;
      }

      public static CultivationActionPayload.Action byId(int id) {
         for (CultivationActionPayload.Action action : values()) {
            if (action.id == id) {
               return action;
            }
         }

         return SELECT_FOCUS;
      }
   }
}
