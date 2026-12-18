package fr.zaneriis.dem.mixin;

import fr.zaneriis.dem.render.EditorRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.SimpleGizmoCollector;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	@Shadow @Final private SimpleGizmoCollector mainThreadGizmos;

	@Inject(method = "extractGizmos", at = @At("HEAD"))
	private void dem$extractEditorGizmos(CallbackInfo ci) {
		try (Gizmos.TemporaryCollection ignored = Gizmos.withCollector(this.mainThreadGizmos)) {
			EditorRenderer.onFrame();
		}
	}
}
