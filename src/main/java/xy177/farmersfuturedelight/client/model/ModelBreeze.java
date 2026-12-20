package xy177.farmersfuturedelight.client.model;

import java.nio.FloatBuffer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import org.lwjgl.BufferUtils;
import xy177.farmersfuturedelight.common.entity.EntityBreeze;

public final class ModelBreeze extends ModelBase {
    private final AnimatedEntityModelParts mesh;
    private final FloatBuffer windModelView;
    private final AnimatedEntityModelParts.Animation idle;
    private final AnimatedEntityModelParts.Animation shoot;
    private final AnimatedEntityModelParts.Animation slide;
    private final AnimatedEntityModelParts.Animation slideBack;
    private final AnimatedEntityModelParts.Animation inhale;
    private final AnimatedEntityModelParts.Animation jump;

    public ModelBreeze(String layer) {
        mesh = new AnimatedEntityModelParts(this, "breeze", layer);
        windModelView = "wind".equals(layer) ? BufferUtils.createFloatBuffer(16) : null;
        idle = mesh.animation("idle");
        shoot = mesh.animation("shoot");
        slide = mesh.animation("slide");
        slideBack = mesh.animation("slide_back");
        inhale = mesh.animation("inhale");
        jump = mesh.animation("jump");
    }

    @Override
    public void render(Entity entity, float swing, float distance, float age, float yaw, float pitch, float scale) {
        EntityBreeze breeze = (EntityBreeze) entity;
        float time = breeze.poseTime(age);
        float idleTime = breeze.idleTime(age);
        float slideTime = breeze.slideTime(age);
        float slideBackTime = breeze.slideBackTime(age);
        float jumpTime = breeze.jumpTime(age);
        mesh.reset();
        if (idleTime >= 0.0F) idle.apply(idleTime, 1.0F);
        if (breeze.pose() == EntityBreeze.SHOOTING) shoot.apply(time, 1.0F);
        if (slideTime >= 0.0F) slide.apply(slideTime, 1.0F);
        if (slideBackTime >= 0.0F) slideBack.apply(slideBackTime, 1.0F);
        if (breeze.pose() == EntityBreeze.INHALING) inhale.apply(time, 1.0F);
        if (jumpTime >= 0.0F) jump.apply(jumpTime, 1.0F);
        if (windModelView == null) mesh.render(scale);
        else mesh.renderSortedUnlit(scale, windModelView);
    }
}
