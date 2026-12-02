package com.xxsx.earth.xuanxue;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public record CultivationStatusPayload(
   double currentMana,
   double maxMana,
   int fieldValue,
   double depletion,
   int remainingTicks,
   int focusId,
   int focusMask,
   int journeyMask,
   int cultivationLevel,
   int focusLevel,
   int focusXp,
   int focusXpNeeded,
   int[] focusLevels,
   int skillRemainingTicks,
   boolean earthHumanLinked,
   double fatigue,
   double bodyIntegrity,
   String sourceKey,
   boolean seated,
   boolean openScreen,
   int realm,
   boolean inSpiritArray
) implements CustomPacketPayload {
   public static final Type<CultivationStatusPayload> TYPE = new Type<>(XuanhuanEarth.id("cultivation_status"));
   public static final StreamCodec<RegistryFriendlyByteBuf, CultivationStatusPayload> CODEC = new StreamCodec<RegistryFriendlyByteBuf, CultivationStatusPayload>() {
      public CultivationStatusPayload decode(RegistryFriendlyByteBuf buf) {
         double currentMana = buf.readDouble();
         double maxMana = buf.readDouble();
         int fieldValue = buf.readVarInt();
         double depletion = buf.readDouble();
         int remainingTicks = buf.readVarInt();
         int focusId = buf.readVarInt();
         int focusMask = buf.readVarInt();
         int journeyMask = buf.readVarInt();
         int cultivationLevel = buf.readVarInt();
         int focusLevel = buf.readVarInt();
         int focusXp = buf.readVarInt();
         int focusXpNeeded = buf.readVarInt();
         int[] focusLevels = new int[CultivationFocus.values().length];

         for (int i = 0; i < focusLevels.length; i++) {
            focusLevels[i] = buf.readVarInt();
         }

         int skillRemainingTicks = buf.readVarInt();
         boolean earthHumanLinked = buf.readBoolean();
         double fatigue = buf.readDouble();
         double bodyIntegrity = buf.readDouble();
         String sourceKey = buf.readUtf();
         boolean seated = buf.readBoolean();
         boolean openScreen = buf.readBoolean();
         int realm = buf.readVarInt();
         boolean inSpiritArray = buf.readBoolean();
         return new CultivationStatusPayload(
            currentMana,
            maxMana,
            fieldValue,
            depletion,
            remainingTicks,
            focusId,
            focusMask,
            journeyMask,
            cultivationLevel,
            focusLevel,
            focusXp,
            focusXpNeeded,
            focusLevels,
            skillRemainingTicks,
            earthHumanLinked,
            fatigue,
            bodyIntegrity,
            sourceKey,
            seated,
            openScreen,
            realm,
            inSpiritArray
         );
      }

      public void encode(RegistryFriendlyByteBuf buf, CultivationStatusPayload payload) {
         buf.writeDouble(payload.currentMana());
         buf.writeDouble(payload.maxMana());
         buf.writeVarInt(payload.fieldValue());
         buf.writeDouble(payload.depletion());
         buf.writeVarInt(payload.remainingTicks());
         buf.writeVarInt(payload.focusId());
         buf.writeVarInt(payload.focusMask());
         buf.writeVarInt(payload.journeyMask());
         buf.writeVarInt(payload.cultivationLevel());
         buf.writeVarInt(payload.focusLevel());
         buf.writeVarInt(payload.focusXp());
         buf.writeVarInt(payload.focusXpNeeded());
         int[] levels = payload.focusLevels();

         for (int i = 0; i < CultivationFocus.values().length; i++) {
            buf.writeVarInt(i < levels.length ? levels[i] : 0);
         }

         buf.writeVarInt(payload.skillRemainingTicks());
         buf.writeBoolean(payload.earthHumanLinked());
         buf.writeDouble(payload.fatigue());
         buf.writeDouble(payload.bodyIntegrity());
         buf.writeUtf(payload.sourceKey());
         buf.writeBoolean(payload.seated());
         buf.writeBoolean(payload.openScreen());
         buf.writeVarInt(payload.realm());
         buf.writeBoolean(payload.inSpiritArray());
      }
   };

   public CultivationStatusPayload(
      double currentMana,
      double maxMana,
      int fieldValue,
      double depletion,
      int remainingTicks,
      int focusId,
      int focusMask,
      int journeyMask,
      int cultivationLevel,
      int focusLevel,
      int focusXp,
      int focusXpNeeded,
      int[] focusLevels,
      int skillRemainingTicks,
      boolean earthHumanLinked,
      double fatigue,
      double bodyIntegrity,
      String sourceKey,
      boolean seated,
      boolean openScreen,
      int realm,
      boolean inSpiritArray
   ) {
      focusLevels = focusLevels == null ? new int[CultivationFocus.values().length] : (int[])focusLevels.clone();
      if (focusLevels.length != CultivationFocus.values().length) {
         int[] normalized = new int[CultivationFocus.values().length];
         System.arraycopy(focusLevels, 0, normalized, 0, Math.min(focusLevels.length, normalized.length));
         focusLevels = normalized;
      }

      this.currentMana = currentMana;
      this.maxMana = maxMana;
      this.fieldValue = fieldValue;
      this.depletion = depletion;
      this.remainingTicks = remainingTicks;
      this.focusId = focusId;
      this.focusMask = focusMask;
      this.journeyMask = journeyMask;
      this.cultivationLevel = cultivationLevel;
      this.focusLevel = focusLevel;
      this.focusXp = focusXp;
      this.focusXpNeeded = focusXpNeeded;
      this.focusLevels = focusLevels;
      this.skillRemainingTicks = skillRemainingTicks;
      this.earthHumanLinked = earthHumanLinked;
      this.fatigue = fatigue;
      this.bodyIntegrity = bodyIntegrity;
      this.sourceKey = sourceKey;
      this.seated = seated;
      this.openScreen = openScreen;
      this.realm = realm;
      this.inSpiritArray = inSpiritArray;
   }

   public int[] focusLevels() {
      return (int[])this.focusLevels.clone();
   }

   public int unlockedMask() {
      return this.focusMask;
   }

   public int focusLevel(CultivationFocus focus) {
      return this.focusLevels[focus.id()];
   }

   public static CultivationStatusPayload empty() {
      return new CultivationStatusPayload(
         0.0,
         20.0,
         0,
         0.0,
         0,
         CultivationFocus.CIRCULATION.id(),
         0,
         0,
         0,
         0,
         0,
         0,
         new int[CultivationFocus.values().length],
         0,
         false,
         0.0,
         1.0,
         "spirituality.earth_xuanxue.source.natural",
         false,
         false,
         0,
         false
      );
   }

   public boolean isUnlocked(CultivationFocus focus) {
      return (this.focusMask & 1 << focus.id()) != 0;
   }

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
