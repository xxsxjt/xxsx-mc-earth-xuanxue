package com.xxsx.earth.xuanxue;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class CultivationNetwork {
   private static final Map<ServerPlayer, CultivationNetwork.HudState> LAST_SENT = new WeakHashMap<>();

   private CultivationNetwork() {
   }

   public static void syncIfChanged(ServerPlayer player) {
      CultivationNetwork.HudState current = CultivationNetwork.HudState.of(
         ArcanaPower.getCurrentMana(player),
         ArcanaPower.getMaxMana(player),
         ArcanaPower.getRealm(player),
         ArcanaPower.getCultivationFocus(player).id(),
         ArcanaPower.getCultivationLevel(player)
      );
      if (!current.equals(LAST_SENT.get(player))) {
         BlockPos pos = player.getVehicle() instanceof MeditationSeatEntity seat ? seat.sourcePos() : player.blockPosition();
         sync(player, pos, false);
      }
   }

   public static void forget(ServerPlayer player) {
      LAST_SENT.remove(player);
   }

   public static void registerPayloads(RegisterPayloadHandlersEvent event) {
      event.registrar("0.7.0-alpha.5")
         .playToClient(CultivationStatusPayload.TYPE, CultivationStatusPayload.CODEC)
         .playToClient(CultivationVisualPayload.TYPE, CultivationVisualPayload.CODEC)
         .playToServer(CultivationActionPayload.TYPE, CultivationActionPayload.CODEC, CultivationNetwork::handleAction);
   }

   public static void sync(ServerPlayer player, BlockPos pos, boolean openScreen) {
      ServerLevel reading = player.level();
      if (reading instanceof ServerLevel) {
         ArcanaChunkField.Reading var12 = Spirituality.reading(reading, pos);
         EarthHumanCompat.HumanSnapshot human = EarthHumanCompat.snapshot(player);
         CultivationFocus focus = ArcanaPower.getCultivationFocus(player);
         int[] focusLevels = new int[CultivationFocus.values().length];

         for (CultivationFocus technique : CultivationFocus.values()) {
            focusLevels[technique.id()] = ArcanaPower.getFocusLevel(player, technique);
         }

         CultivationStatusPayload payload = new CultivationStatusPayload(
            ArcanaPower.getCurrentMana(player),
            ArcanaPower.getMaxMana(player),
            var12.value(),
            var12.depletion(),
            (int)Math.min(2147483647L, ArcanaPower.getQiMeditationCooldownTicks(player, reading)),
            focus.id(),
            ArcanaPower.getCultivationFocusMask(player),
            XuanhuanJourney.reconcile(player),
            ArcanaPower.getCultivationLevel(player),
            ArcanaPower.getFocusLevel(player, focus),
            ArcanaPower.getFocusXp(player, focus),
            ArcanaPower.getFocusXpNeeded(player, focus),
            focusLevels,
            (int)Math.min(2147483647L, ArcanaPower.getSkillCooldownTicks(player, reading)),
            human.linked(),
            human.fatigue(),
            human.bodyIntegrity(),
            var12.mainSourceKey(),
            player.getVehicle() instanceof MeditationSeatEntity,
            openScreen,
            ArcanaPower.getRealm(player),
            ArcanaPower.data(player).getLongOr("earth_arcana.spirit_array_aura_until", 0L) > reading.getGameTime()
         );
         PacketDistributor.sendToPlayer(player, payload);
         LAST_SENT.put(
            player, CultivationNetwork.HudState.of(payload.currentMana(), payload.maxMana(), payload.realm(), payload.focusId(), payload.cultivationLevel())
         );
      }
   }

   public static void broadcastVisual(ServerPlayer player, CultivationVisualAction action) {
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new CultivationVisualPayload(player.getId(), action.id()));
   }

   private static void handleAction(CultivationActionPayload payload, IPayloadContext context) {
      context.enqueueWork(
         () -> {
            if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
               ServerLevel patt1$temp = player.level();
               if (patt1$temp instanceof ServerLevel) {
                  MeditationSeatEntity seat = player.getVehicle() instanceof MeditationSeatEntity meditationSeat ? meditationSeat : null;
                  BlockPos pos = seat == null ? player.blockPosition() : seat.sourcePos();
                  CultivationActionPayload.Action action = payload.action();
                  if (action == CultivationActionPayload.Action.OPEN_PANEL) {
                     sync(player, pos, true);
                     return;
                  }

                  if (action == CultivationActionPayload.Action.REFRESH_STATUS) {
                     sync(player, pos, false);
                     return;
                  }

                  if (action == CultivationActionPayload.Action.STOP_RIDING) {
                     if (seat != null) {
                        player.stopRiding();
                     }

                     sync(player, player.blockPosition(), false);
                     return;
                  }

                  if (action == CultivationActionPayload.Action.PRACTICE) {
                     CultivationPractice.perform(
                        patt1$temp, pos, player, seat == null ? CultivationPractice.Support.FREE : CultivationPractice.Support.CUSHION, false
                     );
                     sync(player, pos, false);
                     return;
                  }

                  if (action == CultivationActionPayload.Action.ACTIVATE_SKILL) {
                     CultivationSkill.activate(patt1$temp, player);
                     sync(player, pos, false);
                     return;
                  }

                  if (action == CultivationActionPayload.Action.BREAKTHROUGH) {
                     RealmBreakthrough.attempt(patt1$temp, player);
                     sync(player, pos, false);
                     return;
                  }

                  if (action == CultivationActionPayload.Action.UNLOCK_TECHNIQUE) {
                     if (payload.focusId() >= 0 && payload.focusId() < CultivationFocus.values().length) {
                        TechniqueUnlockService.attemptUnlock(player, CultivationFocus.byId(payload.focusId()));
                     }

                     sync(player, pos, false);
                     return;
                  }

                  if (action != CultivationActionPayload.Action.SELECT_FOCUS) {
                     return;
                  }

                  CultivationFocus focus = CultivationFocus.byId(payload.focusId());
                  if (!focus.isUnlocked(player)) {
                     player.sendSystemMessage(
                        Component.translatable("message.earth_xuanxue.cultivation.focus.locked", Component.translatable(focus.titleKey()))
                     );
                     sync(player, pos, false);
                     return;
                  }

                  if (ArcanaPower.setCultivationFocus(player, focus)) {
                     patt1$temp.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.55F, 0.85F + focus.id() * 0.08F);
                     if (seat != null) {
                        seat.emitFocusChange(focus);
                     } else {
                        CultivationPractice.emitFocusChange(patt1$temp, pos, focus, false);
                     }
                  }

                  sync(player, pos, false);
                  return;
               }
            }
         }
      );
   }

   record HudState(long currentMana, long maxMana, int realm, int focusId, int cultivationLevel) {
      static CultivationNetwork.HudState of(double currentMana, double maxMana, int realm, int focusId, int cultivationLevel) {
         return new CultivationNetwork.HudState(Math.round(currentMana), Math.round(maxMana), realm, focusId, cultivationLevel);
      }
   }
}
