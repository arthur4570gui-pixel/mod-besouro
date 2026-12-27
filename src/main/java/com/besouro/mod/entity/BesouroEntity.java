package com.besouro.mod.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class BesouroEntity extends Monster implements GeoEntity {
    private static final int GROUND = 0, TAKEOFF = 1, FLYING = 2;
    private static final EntityDataAccessor<Integer> FLIGHT =
            SynchedEntityData.defineId(BesouroEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.besouro.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.besouro.walk");
    private static final RawAnimation ATTACK = RawAnimation.begin()
            .then("animation.besouro.attack", Animation.LoopType.PLAY_ONCE);
    // abre as asas uma vez e depois fica voando
    private static final RawAnimation FLY = RawAnimation.begin()
            .then("animation.besouro.open_wings", Animation.LoopType.PLAY_ONCE)
            .thenLoop("animation.besouro.fly");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private int takeoffTicks;
    private int attackTicks;

    public BesouroEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.ARMOR, 10.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FLIGHT, GROUND);
    }

    private int flight() {
        return entityData.get(FLIGHT);
    }

    private void setFlight(int state) {
        entityData.set(FLIGHT, state);
        setNoGravity(state == FLYING);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        tickAttack();
        tickFlight();
    }

    private void tickFlight() {
        LivingEntity target = getTarget();
        boolean alive = target != null && target.isAlive();

        switch (flight()) {
            case GROUND -> {
                // voa se o alvo estiver longe ou alto
                if (alive && onGround() && (target.getY() - getY() > 3.0D || distanceToSqr(target) > 144.0D)) {
                    takeoffTicks = 32; // duração de open_wings (1,6 s)
                    setFlight(TAKEOFF);
                }
            }
            case TAKEOFF -> {
                getNavigation().stop();
                if (--takeoffTicks <= 0) {
                    setFlight(alive ? FLYING : GROUND);
                }
            }
            case FLYING -> {
                getNavigation().stop();
                if (!alive) {
                    // desce devagar até pousar
                    setNoGravity(false);
                    Vec3 v = getDeltaMovement();
                    setDeltaMovement(v.x * 0.8D, Math.max(v.y, -0.15D), v.z * 0.8D);
                    if (onGround()) setFlight(GROUND);
                    return;
                }
                setNoGravity(true);
                Vec3 to = target.position().add(0, 0.5D, 0).subtract(position());
                if (to.horizontalDistanceSqr() < 6.25D && Math.abs(to.y) < 2.0D) {
                    setFlight(GROUND);
                    return;
                }
                Vec3 wanted = to.normalize().scale(0.45D);
                if (horizontalCollision) wanted = wanted.add(0, 0.35D, 0);
                setDeltaMovement(getDeltaMovement().scale(0.7D).add(wanted.scale(0.3D)));
                float yaw = (float) (Math.atan2(to.z, to.x) * (180.0D / Math.PI)) - 90.0F;
                setYRot(yaw);
                yBodyRot = yaw;
            }
            default -> setFlight(GROUND);
        }
    }

    // o golpe começa a animação; o dano entra no momento do impacto
    @Override
    public boolean doHurtTarget(Entity target) {
        if (attackTicks > 0 || flight() != GROUND) return false;
        attackTicks = 26; // 1,3 s
        triggerAnim("attack", "attack");
        return true;
    }

    private void tickAttack() {
        if (attackTicks <= 0) return;
        attackTicks--;
        LivingEntity target = getTarget();
        if (attackTicks == 15 && target != null && target.isAlive() && distanceToSqr(target) <= 9.0D) {
            super.doHurtTarget(target);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 4, state -> {
            if (flight() != GROUND) return state.setAndContinue(FLY);
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "attack", 2, state -> PlayState.STOP)
                .triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
