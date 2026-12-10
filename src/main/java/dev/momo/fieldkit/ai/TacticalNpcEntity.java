package dev.momo.fieldkit.ai;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.sound.SoundManager;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.HeadsetItem;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2d;

/**
 * Core Deep Combat tactical combatant (logic-first humanoid entity).
 *
 * <p>Architectural guarantees:
 * <ul>
 *   <li><b>Zero wallhack:</b> strict collider line-of-sight raycast, frontal FOV cone, darkness range
 *       penalty, real worn-headset acoustic range scaling, and time-limited Last Known Position (LKP) memory.</li>
 *   <li><b>Pure strength tiers (Lv.1-Lv.6):</b> no rigid combat-role bloat; capability scales via reaction
 *       delay, aim settling curve, cover discipline, flanking, and medical timing (never 100% headshot aimbot).</li>
 *   <li><b>Human-like AI Players &amp; Squad Cohesion:</b> supports Hunter/Tactical/Rat/Panic playstyles
 *       and Solo / Matchmade Random / Duo Friends / Military Squad teamwork dynamics.</li>
 *   <li><b>3-tier distance LOD:</b> 0-48m active (10 Hz), 48-96m mid-range patrol (~1.7 Hz), &gt;96m
 *       hibernated (0.5 Hz) to scale cleanly across 100-chunk raid maps.</li>
 *   <li><b>Genuine TaCZ projectile bridge:</b> initializes {@link IGunOperator} and
 *       {@link AttachmentCacheProperty} cleanly so non-player entities fire real {@link EntityKineticBullet}
 *       rounds and 3P gunshots without NPEs.</li>
 * </ul>
 */
public final class TacticalNpcEntity extends PathfinderMob {
    public enum State {
        PATROL("巡逻"),
        RAT_AMBUSH("暗角静蹲"),
        CHASE_GUNSHOT("追声劝架"),
        FLEE_GUNSHOT("听声避战"),
        INVESTIGATE_LKP("搜查LKP"),
        ENGAGE_COVER("交火架枪"),
        FLANK_REPOSITION("拉枪包抄"),
        RELOAD_COVER("掩体换弹"),
        HEAL_COVER("掩体打药"),
        ABANDON_RETREAT("卖队友撤退");

        public final String zh;
        State(String zh) { this.zh = zh; }
    }

    public static volatile boolean DEBUG_OVERHEAD = false;

    private static final double ACTIVE_LOD_DIST_SQ = 48.0 * 48.0;
    private static final double MID_LOD_DIST_SQ = 96.0 * 96.0;
    private static final double CLOSE_PROXIMITY_FOV_SQ = 4.5 * 4.5;
    private static final double BOSS_ESCORT_MAX_DIST = 6.5;

    private static final EntityDataAccessor<String> DATA_DEBUG_LABEL =
        SynchedEntityData.defineId(TacticalNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_FACTION_ID =
        SynchedEntityData.defineId(TacticalNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_RIG_ID =
        SynchedEntityData.defineId(TacticalNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_PACK_ID =
        SynchedEntityData.defineId(TacticalNpcEntity.class, EntityDataSerializers.STRING);

    // --- Identity & Squad Configuration (persisted in NBT) ---
    private String presetId = "refugee";
    private String zhTitle = "难民";
    private AiFaction faction = AiFaction.REFUGEE;
    private AiTier tier = AiTier.T1_REFUGEE;
    private AiPlayStyle playStyle = AiPlayStyle.PANIC;
    private TeamCohesion cohesion = TeamCohesion.SOLO;
    private String teamId = "";
    private UUID squadLeaderId = null;
    private ResourceLocation equippedGunId = null;
    private ItemStack wornRig = ItemStack.EMPTY;
    private ItemStack wornPack = ItemStack.EMPTY;
    private String callsign = "";
    private String dogTagFaction = "";
    private int operatorLevel = 1;

    // --- Runtime Tactical State ---
    private State state = State.PATROL;
    private Vec3 homePos = null;
    private Vec3 lkpPos = null;
    private long lkpTick = -10000L;
    private LivingEntity visibleTarget = null;
    private int sightTicks = 0;
    private int fireCooldown = 0;
    private int burstRemaining = 0;
    private int burstRestTicks = 0;
    private int magAmmo = 24;
    private int maxMagAmmo = 24;
    private int reloadTicks = 0;
    private int healTicks = 0;
    private int healCharges = 3;
    private int stateTimer = 0;
    private Vec3 moveTarget = null;
    private long lastWakeTick = 0L;
    private boolean gunCacheEvaluated = false;

    public TacticalNpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 5;
        this.setPersistenceRequired();
        this.setCustomNameVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 100.0)
            .add(Attributes.MOVEMENT_SPEED, 0.30)
            .add(Attributes.FOLLOW_RANGE, 68.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.15);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DEBUG_LABEL, "");
        builder.define(DATA_FACTION_ID, AiFaction.REFUGEE.id);
        builder.define(DATA_RIG_ID, "");
        builder.define(DATA_PACK_ID, "");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    // =========================================================================
    // 1. CONFIGURATION & EQUIPMENT
    // =========================================================================

    public void configure(String presetId, String zhTitle, AiFaction faction, AiTier tier,
                          AiPlayStyle playStyle, TeamCohesion cohesion, String teamId) {
        this.presetId = presetId != null ? presetId : "refugee";
        this.zhTitle = zhTitle != null ? zhTitle : "难民";
        this.faction = faction != null ? faction : AiFaction.REFUGEE;
        this.entityData.set(DATA_FACTION_ID, this.faction.id);
        this.tier = tier != null ? tier : AiTier.T1_REFUGEE;
        this.playStyle = playStyle != null ? playStyle : AiPlayStyle.PANIC;
        this.cohesion = cohesion != null ? cohesion : TeamCohesion.SOLO;
        this.teamId = teamId != null ? teamId : "";
        this.homePos = this.position();
        this.healCharges = this.tier.ordinal() >= AiTier.T3_REGULAR.ordinal() ? 4 : 2;

        var hpAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) hpAttr.setBaseValue(this.tier.maxHealth);
        this.setHealth((float) this.tier.maxHealth);
        var spdAttr = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spdAttr != null) spdAttr.setBaseValue(this.tier.moveSpeed);
        updateDebugLabel();
    }

    public void setSquadLeader(UUID leader) {
        this.squadLeaderId = leader;
    }

    public void setOperatorIdentity(String callsign, String dogTagFaction, int operatorLevel) {
        this.callsign = callsign == null ? "" : callsign;
        this.dogTagFaction = dogTagFaction == null ? "" : dogTagFaction;
        this.operatorLevel = Math.max(1, operatorLevel);
    }

    public String callsign() { return callsign; }
    public String dogTagFaction() { return dogTagFaction; }
    public int operatorLevel() { return operatorLevel; }

    public void setWornRig(ItemStack stack) {
        this.wornRig = stack == null ? ItemStack.EMPTY : stack.copy();
        String id = this.wornRig.isEmpty() ? ""
            : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this.wornRig.getItem()).toString();
        this.entityData.set(DATA_RIG_ID, id);
    }

    public void setWornPack(ItemStack stack) {
        this.wornPack = stack == null ? ItemStack.EMPTY : stack.copy();
        String id = this.wornPack.isEmpty() ? ""
            : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this.wornPack.getItem()).toString();
        this.entityData.set(DATA_PACK_ID, id);
    }

    public String wornRigId() { return this.entityData.get(DATA_RIG_ID); }
    public String wornPackId() { return this.entityData.get(DATA_PACK_ID); }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (!wornRig.isEmpty()) {
            this.spawnAtLocation(wornRig.copy());
            wornRig = ItemStack.EMPTY;
            this.entityData.set(DATA_RIG_ID, "");
        }
        if (!wornPack.isEmpty()) {
            this.spawnAtLocation(wornPack.copy());
            wornPack = ItemStack.EMPTY;
            this.entityData.set(DATA_PACK_ID, "");
        }
    }

    public void setEquippedGunId(ResourceLocation gunId) {
        this.equippedGunId = gunId;
        this.gunCacheEvaluated = false;
        if (gunId != null) {
            TimelessAPI.getCommonGunIndex(gunId).ifPresent(idx -> {
                GunData gd = idx.getGunData();
                if (gd != null) {
                    this.maxMagAmmo = Math.max(6, gd.getAmmoAmount());
                    this.magAmmo = this.maxMagAmmo;
                    ensureTaczGunCacheReady(this.getMainHandItem(), gd);
                }
            });
        }
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        super.setItemSlot(slot, stack);
        if (slot == EquipmentSlot.MAINHAND) {
            this.gunCacheEvaluated = false;
        }
    }

    public AiFaction faction() {
        return this.level().isClientSide ? AiFaction.byId(this.entityData.get(DATA_FACTION_ID)) : faction;
    }
    public AiTier tier() { return tier; }
    public AiPlayStyle playStyle() { return playStyle; }
    public TeamCohesion cohesion() { return cohesion; }
    public String teamId() { return teamId; }
    public State tacticalState() { return state; }
    public String debugLabel() { return this.entityData.get(DATA_DEBUG_LABEL); }

    // =========================================================================
    // 2. REALISTIC PERCEPTION (ACOUSTIC + ZERO-WALLHACK VISION)
    // =========================================================================

    /**
     * Hearing multiplier scales directly with the actual worn headset:
     * bare = 1.0x, GSSh-01 (56m) = 1.55x, ComTac VIII (76m) = 1.95x.
     */
    public float hearingMultiplier() {
        float gearMult = 1.0f;
        ItemStack head = this.getItemBySlot(EquipmentSlot.HEAD);
        HeadsetItem worn = null;
        if (head.getItem() instanceof HeadsetItem h) {
            worn = h;
        } else if (!head.isEmpty()) {
            ItemStack attached = ArmorRefit.part(head, ArmorRefit.Slot.HEADSET);
            if (attached.getItem() instanceof HeadsetItem h) worn = h;
        }
        if (worn != null) {
            AcousticProfile p = worn.profile();
            gearMult = p.frontRange() >= 68.0f ? 1.95f : p.frontRange() >= 52.0f ? 1.55f : 1.25f;
        } else if (head.getItem() instanceof dev.momo.fieldkit.armor.TacticalArmor armor) {
            gearMult = armor.hearingMultiplier();
        }
        return tier.baseHearingMult * gearMult;
    }

    /** Called by {@link AcousticStimulusBus} when a real gunshot / footstep / foliage sound reaches this NPC. */
    public void onHearSound(LivingEntity source, Vec3 soundPos, AcousticStimulusBus.Kind kind, double dist) {
        if (!AiFaction.isHostile(faction, teamId, source)) return;
        long now = this.level().getGameTime();
        this.lastWakeTick = now;

        // Do not interrupt active reload, healing, or an active line-of-sight gunfight
        if (state == State.RELOAD_COVER || state == State.HEAL_COVER) return;
        if (visibleTarget != null && visibleTarget.isAlive()) return;

        // PlayStyle controls how human-like AI players & combatants react to gunfire
        if (kind.isGunshot) {
            switch (playStyle) {
                case HUNTER -> {
                    // Streamers & aggressive hunters push toward gunfire to third-party
                    this.lkpPos = soundPos;
                    this.lkpTick = now;
                    enterState(State.CHASE_GUNSHOT, 160);
                    this.moveTarget = soundPos;
                    return;
                }
                case RAT -> {
                    // Rats immediately route AWAY from nearby gunfire or freeze in a dark ambush corner
                    if (dist < 28.0) {
                        Vec3 awayDir = safeHorizontalDir(soundPos, this.position());
                        double fleeDist = 18.0 + this.random.nextDouble() * 10.0;
                        enterState(State.FLEE_GUNSHOT, 120);
                        this.moveTarget = this.position().add(awayDir.scale(fleeDist));
                    } else {
                        enterState(State.RAT_AMBUSH, 180);
                        this.moveTarget = findNearbyCover(soundPos);
                    }
                    return;
                }
                case PANIC -> {
                    if (dist < 24.0) {
                        Vec3 awayDir = safeHorizontalDir(soundPos, this.position());
                        enterState(State.FLEE_GUNSHOT, 80);
                        this.moveTarget = this.position().add(awayDir.scale(14.0));
                        return;
                    }
                }
                case TACTICAL -> {
                    if (dist <= 52.0) {
                        this.lkpPos = soundPos;
                        this.lkpTick = now;
                        enterState(State.INVESTIGATE_LKP, 140);
                        this.moveTarget = soundPos;
                        return;
                    }
                }
            }
        }

        // Non-gunshot sounds (sprinting footsteps, bush rustle, reload/heal): alert toward origin
        if (dist <= 26.0 * hearingMultiplier()) {
            this.lkpPos = soundPos;
            this.lkpTick = now;
            if (playStyle == AiPlayStyle.RAT) {
                enterState(State.RAT_AMBUSH, 120);
                this.getLookControl().setLookAt(soundPos.x, soundPos.y + 1.0, soundPos.z);
            } else {
                enterState(State.INVESTIGATE_LKP, 100);
                this.moveTarget = soundPos;
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean ok = super.hurt(source, amount);
        if (ok && !this.level().isClientSide && source.getEntity() instanceof LivingEntity attacker) {
            long now = this.level().getGameTime();
            this.lastWakeTick = now;
            if (AiFaction.isHostile(faction, teamId, attacker)) {
                // Realistic incoming-fire direction awareness (still requires LOS raycast to shoot back!)
                this.lkpPos = attacker.position();
                this.lkpTick = now;
                SquadBlackboard board = SquadBlackboard.get(teamId);
                if (board != null) {
                    board.reportSighting(this.getUUID(), attacker.getUUID(), attacker.position(), now);
                }

                if (this.getHealth() / this.getMaxHealth() <= tier.healHpRatio
                    && healCharges > 0 && state != State.HEAL_COVER) {
                    enterState(State.HEAL_COVER, 55);
                    this.healTicks = 48;
                    this.moveTarget = findNearbyCover(attacker.position());
                } else if (state == State.PATROL || state == State.RAT_AMBUSH || state == State.FLEE_GUNSHOT) {
                    enterState(State.ENGAGE_COVER, 100);
                    this.moveTarget = findNearbyCover(attacker.position());
                }
            }
        }
        return ok;
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!this.level().isClientSide) {
            SquadBlackboard board = SquadBlackboard.get(teamId);
            if (board != null) {
                board.recordAllyDeath(this.position(), this.level().getGameTime());
            }
        }
    }

    // =========================================================================
    // 3. THREE-TIER DISTANCE LOD & CORE TACTICAL DECISION BRAIN
    // =========================================================================

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide || !(this.level() instanceof ServerLevel serverLevel)) return;
        if (homePos == null) homePos = this.position();

        long now = serverLevel.getGameTime();

        // 3-tier distance LOD for 100-chunk maps
        double nearestPlayerSq = nearestPlayerDistSq(serverLevel);
        boolean recentlyAwake = (now - lastWakeTick) < 120;
        int tickStride;
        if (nearestPlayerSq <= ACTIVE_LOD_DIST_SQ || recentlyAwake) {
            tickStride = 2;  // 0-48m: active combat cadence (10 Hz)
        } else if (nearestPlayerSq <= MID_LOD_DIST_SQ) {
            tickStride = 12; // 48-96m: mid-range patrol/alert cadence
        } else {
            tickStride = 40; // >96m: hibernated standby (near-zero TPS cost)
        }

        // Fast per-tick combat timers
        if (fireCooldown > 0) fireCooldown--;
        if (burstRestTicks > 0) burstRestTicks--;
        if (stateTimer > 0) stateTimer--;

        if (state == State.RELOAD_COVER) {
            tickReload(serverLevel);
            if ((this.tickCount % 5) == 0) updateDebugLabel();
            return;
        }
        if (state == State.HEAL_COVER) {
            tickHeal(serverLevel);
            if ((this.tickCount % 5) == 0) updateDebugLabel();
            return;
        }

        // Smooth combat firing tick when we hold verified line-of-sight
        if (visibleTarget != null && visibleTarget.isAlive()
            && AiFaction.isHostile(faction, teamId, visibleTarget)
            && canSeeCleanly(visibleTarget)) {
            sightTicks++;
            this.lkpPos = visibleTarget.position();
            this.lkpTick = now;
            this.getLookControl().setLookAt(visibleTarget, 35.0f, 35.0f);
            tryShootBurst(serverLevel, visibleTarget);
        } else {
            visibleTarget = null;
            sightTicks = 0;
        }

        // Stagger brain ticks by entity ID so squads never spike the same server tick
        if (((this.tickCount + this.getId()) % tickStride) != 0) return;

        // Periodic housekeeping on static blackboard map (low-frequency)
        if ((now & 255) == 0 && (this.getId() & 7) == 0) {
            SquadBlackboard.pruneStale(now);
        }

        runTacticalBrain(serverLevel, now, tickStride);
        updateDebugLabel();
    }

    private void runTacticalBrain(ServerLevel level, long now, int tickStride) {
        SquadBlackboard board = SquadBlackboard.get(teamId);

        // 1. Matchmade random squad abandonment check when a teammate drops
        if (board != null && cohesion != TeamCohesion.SOLO) {
            if (cohesion.abandonOnDeathChance > 0f
                && state != State.ABANDON_RETREAT
                && board.recentAllyDeath(now, 40)
                && this.random.nextFloat() < cohesion.abandonOnDeathChance * 0.25f) {
                Vec3 deathPos = board.lastAllyDeathPos();
                if (deathPos != null) {
                    Vec3 runDir = safeHorizontalDir(deathPos, this.position());
                    enterState(State.ABANDON_RETREAT, 180);
                    this.moveTarget = this.position().add(runDir.scale(26.0));
                }
            }
        }

        // 2. Vision Scan (ONLY within active/mid range; ZERO wallhack)
        if (tickStride <= 12) {
            LivingEntity spotted = scanVisibleEnemy(level);
            if (spotted != null) {
                // Rat ambush discipline: if hiding at medium range & enemy is looking toward us, stay hidden
                Vec3 fromEnemyToUs = safeNormalize(this.position().subtract(spotted.position()), new Vec3(1, 0, 0));
                boolean ratHold = (playStyle == AiPlayStyle.RAT
                    && state == State.RAT_AMBUSH
                    && spotted.distanceTo(this) > 12.0
                    && spotted.getLookAngle().dot(fromEnemyToUs) > 0.35);
                if (!ratHold) {
                    visibleTarget = spotted;
                    lkpPos = spotted.position();
                    lkpTick = now;
                    if (board != null) {
                        board.reportSighting(this.getUUID(), spotted.getUUID(), lkpPos, now);
                    }
                }
            } else if (board != null && cohesion != TeamCohesion.SOLO && visibleTarget == null) {
                SquadBlackboard.LkpReport shared = board.freshestVisibleTo(this.getUUID(), cohesion.calloutDelayTicks, now);
                if (shared != null && (lkpPos == null || shared.reportedAtTick() > lkpTick)) {
                    boolean mustScreenForBoss = (tier == AiTier.T5_BOSS_GUARD
                        && squadLeaderId != null
                        && shared.reporterId().equals(squadLeaderId));
                    if (mustScreenForBoss || this.random.nextFloat() <= cohesion.assistChance) {
                        lkpPos = shared.pos();
                        lkpTick = shared.reportedAtTick();
                        if (state == State.PATROL || state == State.RAT_AMBUSH) {
                            enterState(State.INVESTIGATE_LKP, 120);
                            moveTarget = lkpPos;
                        }
                    }
                }
            }
        }

        // 3. Self-preservation (reload / heal behind cover)
        if (magAmmo <= 0) {
            enterState(State.RELOAD_COVER, 46);
            reloadTicks = 42;
            moveTarget = lkpPos != null ? findNearbyCover(lkpPos) : this.position();
            AcousticStimulusBus.emit(level, this, this.position(), AcousticStimulusBus.Kind.TACTICAL_ACTION);
            return;
        }
        if (this.getHealth() / this.getMaxHealth() <= tier.healHpRatio && healCharges > 0 && visibleTarget == null) {
            enterState(State.HEAL_COVER, 55);
            healTicks = 48;
            moveTarget = lkpPos != null ? findNearbyCover(lkpPos) : this.position();
            AcousticStimulusBus.emit(level, this, this.position(), AcousticStimulusBus.Kind.TACTICAL_ACTION);
            return;
        }

        // 4. Active Line-of-Sight Engagement
        if (visibleTarget != null && visibleTarget.isAlive()) {
            this.setShiftKeyDown(false);
            if (state != State.ENGAGE_COVER && state != State.FLANK_REPOSITION) {
                enterState(State.ENGAGE_COVER, 60);
                moveTarget = this.random.nextFloat() < tier.coverSkill
                    ? findNearbyCover(visibleTarget.position())
                    : null;
            }
            // High-tier AI actively repositions instead of peeking the same corner forever
            if (stateTimer <= 0 && this.random.nextFloat() < tier.flankChance) {
                boolean canFlank = (board == null) || board.tryClaimFlank(this.getUUID(), now, 80);
                if (canFlank) {
                    enterState(State.FLANK_REPOSITION, 70);
                    moveTarget = computeFlankPos(visibleTarget.position());
                } else {
                    enterState(State.ENGAGE_COVER, 50);
                    moveTarget = findNearbyCover(visibleTarget.position());
                }
            }
            if (moveTarget != null && this.position().distanceToSqr(moveTarget) > 2.2) {
                double spd = playStyle == AiPlayStyle.HUNTER ? 1.18 : 1.02;
                this.getNavigation().moveTo(moveTarget.x, moveTarget.y, moveTarget.z, spd);
            } else if (tier.ordinal() >= AiTier.T2_MILITIA.ordinal() && this.random.nextFloat() < 0.35f) {
                // Subtle tactical strafe while holding LOS
                Vec3 side = safeHorizontalDir(this.position(), computeFlankPos(visibleTarget.position())).scale(2.5);
                this.getNavigation().moveTo(this.getX() + side.x, this.getY(), this.getZ() + side.z, 0.85);
            }
            return;
        }

        // 5. Non-LOS State Machine (Gunshot reaction, LKP search, Rat ambush, Escort, Patrol)
        switch (state) {
            case CHASE_GUNSHOT, INVESTIGATE_LKP -> {
                this.setShiftKeyDown(false);
                if (lkpPos == null || (now - lkpTick) > 280 || stateTimer <= 0) {
                    lkpPos = null;
                    enterState(playStyle == AiPlayStyle.RAT ? State.RAT_AMBUSH : State.PATROL, 100);
                } else if (this.position().distanceToSqr(lkpPos) > 9.0) {
                    double spd = state == State.CHASE_GUNSHOT ? 1.24 : 1.0;
                    this.getNavigation().moveTo(lkpPos.x, lkpPos.y, lkpPos.z, spd);
                    this.getLookControl().setLookAt(lkpPos.x, lkpPos.y + 1.2, lkpPos.z);
                } else {
                    // Reached LKP and found no one: scan briefly, then return to patrol
                    this.getNavigation().stop();
                    if (stateTimer <= 20) {
                        lkpPos = null;
                        enterState(State.PATROL, 80);
                    }
                }
            }
            case FLEE_GUNSHOT, ABANDON_RETREAT -> {
                this.setShiftKeyDown(false);
                if (moveTarget != null && this.position().distanceToSqr(moveTarget) > 4.0 && stateTimer > 0) {
                    this.getNavigation().moveTo(moveTarget.x, moveTarget.y, moveTarget.z, 1.28);
                } else {
                    enterState(playStyle == AiPlayStyle.RAT ? State.RAT_AMBUSH : State.PATROL, 120);
                }
            }
            case RAT_AMBUSH -> {
                this.setShiftKeyDown(true); // Quiet crouching rat posture
                if (moveTarget != null && this.position().distanceToSqr(moveTarget) > 2.2) {
                    this.getNavigation().moveTo(moveTarget.x, moveTarget.y, moveTarget.z, 0.72);
                } else {
                    this.getNavigation().stop();
                }
                if (stateTimer <= 0) {
                    enterState(State.PATROL, 90);
                }
            }
            default -> {
                this.setShiftKeyDown(false);
                // Escort / Squad regroup discipline (Boss Guards hug tightly around their Boss)
                if (squadLeaderId != null && cohesion != TeamCohesion.SOLO
                    && level.getEntity(squadLeaderId) instanceof LivingEntity leader && leader.isAlive()) {
                    double maxDist = (tier == AiTier.T5_BOSS_GUARD) ? BOSS_ESCORT_MAX_DIST : cohesion.maxRegroupDist;
                    if (this.distanceTo(leader) > maxDist) {
                        this.getNavigation().moveTo(leader, tier == AiTier.T5_BOSS_GUARD ? 1.15 : 1.05);
                        return;
                    }
                }
                // Lightweight waypoint patrol around homePos
                if (stateTimer <= 0 || this.getNavigation().isDone()) {
                    if (playStyle == AiPlayStyle.RAT && this.random.nextFloat() < 0.55f) {
                        enterState(State.RAT_AMBUSH, 160);
                        moveTarget = findNearbyCover(homePos.add(random.nextGaussian() * 8, 0, random.nextGaussian() * 8));
                    } else {
                        double rx = homePos.x + (random.nextDouble() - 0.5) * 18.0;
                        double rz = homePos.z + (random.nextDouble() - 0.5) * 18.0;
                        this.getNavigation().moveTo(rx, homePos.y, rz, 0.78);
                        stateTimer = 70 + random.nextInt(80);
                    }
                }
            }
        }
    }

    // =========================================================================
    // 4. COMBAT EXECUTION (BURST FIRE, TACZ PROJECTILE BRIDGE, RELOAD, HEAL)
    // =========================================================================

    private void tickReload(ServerLevel level) {
        if (moveTarget != null && this.position().distanceToSqr(moveTarget) > 2.2) {
            this.getNavigation().moveTo(moveTarget.x, moveTarget.y, moveTarget.z, 1.05);
        }
        if (--reloadTicks <= 0) {
            magAmmo = maxMagAmmo;
            level.playSound(null, this.getX(), this.getY() + 1.2, this.getZ(),
                SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.HOSTILE, 0.45f, 1.45f);
            enterState(lkpPos != null ? State.ENGAGE_COVER : State.PATROL, 60);
        }
    }

    private void tickHeal(ServerLevel level) {
        this.setShiftKeyDown(true);
        if (moveTarget != null && this.position().distanceToSqr(moveTarget) > 2.2) {
            this.getNavigation().moveTo(moveTarget.x, moveTarget.y, moveTarget.z, 1.08);
        } else {
            this.getNavigation().stop();
        }
        if (--healTicks <= 0) {
            this.setShiftKeyDown(false);
            if (healCharges > 0) {
                healCharges--;
                this.heal(35.0f); // ETD-4 tactical bandage equivalent
                level.playSound(null, this.getX(), this.getY() + 1.2, this.getZ(),
                    SoundEvents.WOOL_PLACE, SoundSource.HOSTILE, 0.5f, 1.1f);
            }
            enterState(lkpPos != null ? State.ENGAGE_COVER : State.PATROL, 60);
        }
    }

    private void tryShootBurst(ServerLevel level, LivingEntity target) {
        if (magAmmo <= 0 || fireCooldown > 0 || burstRestTicks > 0) return;
        // Readable first-shot reaction delay prevents unfair instant snap-shots
        if (sightTicks < tier.reactionTicks) return;
        // Friendly-fire safety: hold fire if a squadmate is standing directly in our barrel line
        if (hasFriendlyInLineOfFire(level, target)) return;

        if (burstRemaining <= 0) {
            burstRemaining = tier.burstMin + this.random.nextInt(Math.max(1, tier.burstMax - tier.burstMin + 1));
        }

        // Aim settling curve: loose initial spread tightens smoothly while target stays exposed
        float settle = Math.clamp((float) (sightTicks - tier.reactionTicks) / Math.max(1.0f, tier.aimSettleTicks), 0.0f, 1.0f);
        float spreadDeg = tier.baseSpreadDeg + (tier.settledSpreadDeg - tier.baseSpreadDeg) * settle;

        // Capped intentional headshot rate (aims center-of-mass by default)
        boolean aimHead = this.random.nextFloat() < tier.headshotCap;
        double targetY = aimHead ? target.getEyeY() - 0.08 : target.getY() + target.getBbHeight() * 0.62;
        Vec3 aimPoint = new Vec3(target.getX(), targetY, target.getZ());
        Vec3 eye = this.getEyePosition();
        Vec3 dir = aimPoint.subtract(eye);
        double horiz = Math.hypot(dir.x, dir.z);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dir.y, Math.max(1e-4, horiz))));
        float yaw = (float) (Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90.0);

        pitch += (float) (this.random.nextGaussian() * spreadDeg * 0.65);
        yaw += (float) (this.random.nextGaussian() * spreadDeg * 0.65);

        fireRealTaczBullet(level, pitch, yaw);
        magAmmo--;
        burstRemaining--;

        int shotInterval = 3; // default ~400 RPM cadence; overridden by gun RPM
        if (equippedGunId != null) {
            var opt = TimelessAPI.getCommonGunIndex(equippedGunId);
            if (opt.isPresent() && opt.get().getGunData() != null) {
                int rpm = Math.max(120, opt.get().getGunData().getRoundsPerMinute());
                shotInterval = Math.max(2, (int) Math.round(1200.0 / rpm));
            }
        }
        fireCooldown = shotInterval;
        if (burstRemaining <= 0) {
            burstRestTicks = tier.burstCooldownTicks + this.random.nextInt(5);
        }
    }

    /**
     * Initializes TaCZ's {@link IGunOperator} {@link AttachmentCacheProperty} on this non-player entity.
     *
     * <p>TaCZ's {@link EntityKineticBullet} constructor calls
     * {@code Objects.requireNonNull(IGunOperator.fromLivingEntity(shooter).getCacheProperty())}.
     * Players populate this cache when drawing hotbar items; NPCs MUST evaluate it explicitly before spawning bullets.
     */
    private boolean ensureTaczGunCacheReady(ItemStack gunStack, GunData gunData) {
        if (gunStack.isEmpty() || gunData == null) return false;
        IGunOperator op = IGunOperator.fromLivingEntity(this);
        if (op == null) return false;

        ShooterDataHolder holder = op.getDataHolder();
        if (holder != null && holder.currentGunItem == null) {
            op.initialData();
            holder.setCurrentGunItem(this::getMainHandItem);
        }
        AttachmentCacheProperty cache = op.getCacheProperty();
        if (cache == null) {
            cache = new AttachmentCacheProperty();
            op.updateCacheProperty(cache);
            gunCacheEvaluated = false;
        }
        if (!gunCacheEvaluated) {
            cache.eval(gunStack, gunData);
            gunCacheEvaluated = true;
        }
        return op.getCacheProperty() != null;
    }

    /**
     * Fires a genuine TaCZ {@link EntityKineticBullet} directly (bypassing player-only draw animations).
     * Because this does not fire TaCZ's {@code GunFireEvent}, we explicitly emit a single
     * {@link AcousticStimulusBus} gunshot pulse here.
     */
    private void fireRealTaczBullet(ServerLevel level, float pitch, float yaw) {
        ItemStack gunStack = this.getMainHandItem();
        if (equippedGunId != null && !gunStack.isEmpty()) {
            var opt = TimelessAPI.getCommonGunIndex(equippedGunId);
            if (opt.isPresent()) {
                CommonGunIndex idx = opt.get();
                GunData gd = idx.getGunData();
                BulletData bd = idx.getBulletData();
                if (gd != null && bd != null && ensureTaczGunCacheReady(gunStack, gd)) {
                    ResourceLocation ammoId = gd.getAmmoId();
                    ResourceLocation displayId = (gunStack.getItem() instanceof IGun ig)
                        ? ig.getGunDisplayId(gunStack)
                        : DefaultAssets.DEFAULT_GUN_DISPLAY_ID;
                    if (displayId == null) displayId = DefaultAssets.DEFAULT_GUN_DISPLAY_ID;
                    boolean tracer = (magAmmo % 3 == 0);

                    EntityKineticBullet bullet = new EntityKineticBullet(
                        level, this, gunStack, ammoId, equippedGunId, displayId, tracer, gd, bd
                    );
                    float velocity = Math.max(1.5f, bd.getSpeed() * 0.05f);
                    bullet.shootFromRotation(this, pitch, yaw, 0.0f, velocity, new Vector2d(0.0, 0.0));
                    level.addFreshEntity(bullet);

                    SoundManager.sendSoundToNearby(this, 85, equippedGunId, displayId, SoundManager.SHOOT_3P_SOUND, 1.0f, 1.0f);
                    AcousticStimulusBus.emit(level, this, this.getEyePosition(), AcousticStimulusBus.Kind.GUNSHOT_LOUD);
                    return;
                }
            }
        }
        // Safe fallback when no TaCZ gunpack is installed
        level.playSound(null, this.getX(), this.getEyeY(), this.getZ(),
            SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 0.9f, 1.15f);
    }

    // =========================================================================
    // 5. GEOMETRY & VISIBILITY HELPERS
    // =========================================================================

    /** Strict zero-wallhack vision scan: checks distance, darkness, frontal FOV cone, and collider raycast. */
    private LivingEntity scanVisibleEnemy(ServerLevel level) {
        float range = tier.sightRange;
        if (level.getMaxLocalRawBrightness(this.blockPosition()) < 6) {
            range *= 0.62f; // Realistic night/dark-corner vision penalty
        }
        AABB box = this.getBoundingBox().inflate(range, 16.0, range);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e != this && AiFaction.isHostile(faction, teamId, e));

        LivingEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        Vec3 look = safeNormalize(this.getLookAngle(), new Vec3(0, 0, 1));

        for (LivingEntity cand : candidates) {
            double dSq = this.distanceToSqr(cand);
            if (dSq > range * range || dSq >= bestDistSq) continue;
            // ~140-degree frontal cone (360-degree awareness only within close 4.5m proximity)
            Vec3 toCand = safeNormalize(cand.getEyePosition().subtract(this.getEyePosition()), look);
            if (dSq > CLOSE_PROXIMITY_FOV_SQ && look.dot(toCand) < -0.25) continue;
            if (!canSeeCleanly(cand)) continue;
            best = cand;
            bestDistSq = dSq;
        }
        return best;
    }

    private boolean canSeeCleanly(LivingEntity target) {
        Vec3 start = this.getEyePosition();
        Vec3 end = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.72, target.getZ());
        HitResult hit = this.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS;
    }

    /** Prevents squadmates from firing straight through an ally standing between them and the enemy. */
    private boolean hasFriendlyInLineOfFire(ServerLevel level, LivingEntity target) {
        Vec3 start = this.getEyePosition();
        Vec3 end = target.getEyePosition();
        AABB rayBox = new AABB(start, end).inflate(0.5);
        List<TacticalNpcEntity> allies = level.getEntitiesOfClass(TacticalNpcEntity.class, rayBox,
            npc -> npc != this && npc.isAlive() && !AiFaction.isHostile(faction, teamId, npc));
        for (TacticalNpcEntity ally : allies) {
            if (ally.getBoundingBox().inflate(0.25).clip(start, end).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Searches nearby walkable positions (requiring sturdy solid ground underneath) that break line-of-sight
     * to {@code threatPos}. Never selects midair ledges or cliff drop-offs.
     */
    private Vec3 findNearbyCover(Vec3 threatPos) {
        Vec3 awayDir = safeHorizontalDir(threatPos, this.position());
        BlockPos base = this.blockPosition();
        Vec3 best = this.position();
        double bestScore = -1e9;
        for (int i = 0; i < 8; i++) {
            double ang = (Math.PI * 2.0 * i) / 8.0;
            int radius = 3 + random.nextInt(4);
            int dx = (int) Math.round(Math.cos(ang) * radius);
            int dz = (int) Math.round(Math.sin(ang) * radius);
            BlockPos cand = findWalkableAt(base.offset(dx, 0, dz));
            if (cand == null) continue;

            Vec3 eyeCand = Vec3.atCenterOf(cand).add(0, 1.2, 0);
            HitResult blockCheck = this.level().clip(new ClipContext(
                eyeCand, threatPos.add(0, 1.2, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            double awayBonus = safeHorizontalDir(this.position(), eyeCand).dot(awayDir) * 2.0;
            double score = (blockCheck.getType() == HitResult.Type.BLOCK ? 10.0 : 0.0)
                + awayBonus - eyeCand.distanceTo(this.position()) * 0.4;
            if (score > bestScore) {
                bestScore = score;
                best = Vec3.atBottomCenterOf(cand);
            }
        }
        return best;
    }

    private BlockPos findWalkableAt(BlockPos pos) {
        for (int dy : new int[] { 0, 1, -1 }) {
            BlockPos p = pos.above(dy);
            if (!this.level().getBlockState(p).isAir()) continue;
            if (!this.level().getBlockState(p.above()).isAir()) continue;
            if (!this.level().getBlockState(p.below()).isFaceSturdy(this.level(), p.below(), Direction.UP)) continue;
            return p;
        }
        return null;
    }

    private Vec3 computeFlankPos(Vec3 targetPos) {
        Vec3 toTarget = targetPos.subtract(this.position());
        double dist = Math.max(6.0, toTarget.horizontalDistance());
        Vec3 forward = safeHorizontalDir(this.position(), targetPos);
        Vec3 perp = new Vec3(-forward.z, 0.0, forward.x);
        if (this.random.nextBoolean()) perp = perp.scale(-1.0);
        return this.position().add(perp.scale(Math.min(10.0, dist * 0.45))).add(forward.scale(3.0));
    }

    private static Vec3 safeHorizontalDir(Vec3 from, Vec3 to) {
        Vec3 diff = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        return diff.lengthSqr() > 1e-6 ? diff.normalize() : new Vec3(1.0, 0.0, 0.0);
    }

    private static Vec3 safeNormalize(Vec3 v, Vec3 fallback) {
        return v != null && v.lengthSqr() > 1e-6 ? v.normalize() : fallback;
    }

    private double nearestPlayerDistSq(ServerLevel level) {
        double best = Double.MAX_VALUE;
        for (Player p : level.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            double d = this.distanceToSqr(p);
            if (d < best) best = d;
        }
        return best;
    }

    private void enterState(State next, int durationTicks) {
        this.state = next;
        this.stateTimer = durationTicks;
    }

    private void updateDebugLabel() {
        if (!DEBUG_OVERHEAD) {
            if (!this.entityData.get(DATA_DEBUG_LABEL).isEmpty()) {
                this.entityData.set(DATA_DEBUG_LABEL, "");
            }
            return;
        }
        String lbl = String.format("[%s %s·%s | %s | HP %.0f | %d/%d]",
            tier.badge, zhTitle, playStyle.zhLabel, state.zh, this.getHealth(), magAmmo, maxMagAmmo);
        this.entityData.set(DATA_DEBUG_LABEL, lbl);
    }

    @Override
    public Component getName() {
        return Component.literal(zhTitle);
    }

    // =========================================================================
    // 6. NBT PERSISTENCE
    // =========================================================================

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("dc_preset", presetId);
        tag.putString("dc_title", zhTitle);
        tag.putString("dc_faction", faction.id);
        tag.putString("dc_tier", tier.id);
        tag.putString("dc_style", playStyle.id);
        tag.putString("dc_cohesion", cohesion.id);
        tag.putString("dc_team", teamId);
        if (squadLeaderId != null) tag.putUUID("dc_leader", squadLeaderId);
        if (homePos != null) {
            tag.putDouble("dc_home_x", homePos.x);
            tag.putDouble("dc_home_y", homePos.y);
            tag.putDouble("dc_home_z", homePos.z);
        }
        if (equippedGunId != null) tag.putString("dc_gun", equippedGunId.toString());
        if (!wornRig.isEmpty()) tag.put("dc_rig", wornRig.save(this.registryAccess()));
        if (!wornPack.isEmpty()) tag.put("dc_pack", wornPack.save(this.registryAccess()));
        if (!callsign.isEmpty()) tag.putString("dc_callsign", callsign);
        if (!dogTagFaction.isEmpty()) tag.putString("dc_tag_faction", dogTagFaction);
        tag.putInt("dc_op_lv", operatorLevel);
        tag.putInt("dc_mag", magAmmo);
        tag.putInt("dc_heals", healCharges);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("dc_preset")) presetId = tag.getString("dc_preset");
        if (tag.contains("dc_title")) zhTitle = tag.getString("dc_title");
        if (tag.contains("dc_faction")) {
            faction = AiFaction.byId(tag.getString("dc_faction"));
            this.entityData.set(DATA_FACTION_ID, faction.id);
        }
        if (tag.contains("dc_tier")) tier = AiTier.byId(tag.getString("dc_tier"));
        if (tag.contains("dc_style")) playStyle = AiPlayStyle.byId(tag.getString("dc_style"));
        if (tag.contains("dc_cohesion")) cohesion = TeamCohesion.byId(tag.getString("dc_cohesion"));
        if (tag.contains("dc_team")) teamId = tag.getString("dc_team");
        if (tag.hasUUID("dc_leader")) squadLeaderId = tag.getUUID("dc_leader");
        if (tag.contains("dc_home_x") && tag.contains("dc_home_y") && tag.contains("dc_home_z")) {
            homePos = new Vec3(tag.getDouble("dc_home_x"), tag.getDouble("dc_home_y"), tag.getDouble("dc_home_z"));
        }
        if (tag.contains("dc_gun")) setEquippedGunId(ResourceLocation.tryParse(tag.getString("dc_gun")));
        if (tag.contains("dc_rig")) setWornRig(ItemStack.parseOptional(this.registryAccess(), tag.getCompound("dc_rig")));
        if (tag.contains("dc_pack")) setWornPack(ItemStack.parseOptional(this.registryAccess(), tag.getCompound("dc_pack")));
        if (tag.contains("dc_callsign")) callsign = tag.getString("dc_callsign");
        if (tag.contains("dc_tag_faction")) dogTagFaction = tag.getString("dc_tag_faction");
        if (tag.contains("dc_op_lv")) operatorLevel = Math.max(1, tag.getInt("dc_op_lv"));
        if (tag.contains("dc_mag")) magAmmo = tag.getInt("dc_mag");
        if (tag.contains("dc_heals")) healCharges = tag.getInt("dc_heals");
        this.gunCacheEvaluated = false;
    }
}
