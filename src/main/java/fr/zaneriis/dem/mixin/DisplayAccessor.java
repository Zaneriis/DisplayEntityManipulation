package fr.zaneriis.dem.mixin;

import com.mojang.math.Transformation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Display;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayAccessor {
	@Invoker("createTransformation")
	static Transformation dem$createTransformation(SynchedEntityData data) { throw new AssertionError(); }

	@Accessor("DATA_TRANSLATION_ID")
	static EntityDataAccessor<Vector3fc> dem$translationId() { throw new AssertionError(); }

	@Accessor("DATA_SCALE_ID")
	static EntityDataAccessor<Vector3fc> dem$scaleId() { throw new AssertionError(); }

	@Accessor("DATA_LEFT_ROTATION_ID")
	static EntityDataAccessor<Quaternionfc> dem$leftRotationId() { throw new AssertionError(); }

	@Accessor("DATA_RIGHT_ROTATION_ID")
	static EntityDataAccessor<Quaternionfc> dem$rightRotationId() { throw new AssertionError(); }

	@Accessor("DATA_TRANSFORMATION_INTERPOLATION_DURATION_ID")
	static EntityDataAccessor<Integer> dem$interpolationDurationId() { throw new AssertionError(); }
}
