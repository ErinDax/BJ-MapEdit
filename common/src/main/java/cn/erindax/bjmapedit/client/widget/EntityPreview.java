package cn.erindax.bjmapedit.client.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EntityPreview {
	private static int nextPreviewId = -1;

	private EntityPreview() {
	}

	public static <T extends Entity> T withPreviewId(T entity) {
		entity.setId(nextPreviewId--);
		return entity;
	}

	public static void render(GuiGraphicsExtractor g, Entity entity, int centerX, int centerY, int width, int height, float scale,
			Vector3f translation, Quaternionf rotation, Quaternionf camera) {
		EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity).createRenderState(entity, 1.0F);
		state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
		state.shadowPieces.clear();
		state.outlineColor = 0;
		int x0 = centerX - width / 2;
		int y0 = centerY - height / 2;
		g.entity(state, scale, translation, rotation, camera, x0, y0, x0 + width, y0 + height);
	}
}
