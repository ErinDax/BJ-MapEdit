package cn.erindax.bjmapedit.client.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

public final class CameraTool {
	private static final DustParticleOptions PATH = new DustParticleOptions(new Vector3f(1.0F, 0.62F, 0.15F), 0.8F);
	private static final DustParticleOptions KEY = new DustParticleOptions(new Vector3f(0.3F, 1.0F, 0.4F), 1.6F);
	private static final DustParticleOptions LOOK = new DustParticleOptions(new Vector3f(0.35F, 0.7F, 1.0F), 0.7F);

	private static CameraData shown;
	private static String shownJson;
	private static List<CameraData.Frame> shownFrames = List.of();
	private static CameraData recording;
	private static int recEvery = 5;
	private static int recTick;
	private static int tick;

	private CameraTool() {}

	public static void show(CameraData d) {
		shown = d;
	}

	public static boolean showing() {
		return shown != null;
	}

	public static boolean recording() {
		return recording != null;
	}

	public static void startRecording(CameraData d, int every) {
		recording = d;
		recEvery = Math.max(1, every);
		recTick = recEvery;
	}

	public static boolean stopRecording() {
		boolean was = recording != null;
		recording = null;
		return was;
	}

	public static CameraData.Key here(Minecraft mc) {
		if (mc.player == null) return null;
		Vec3 eye = mc.player.getEyePosition();
		return new CameraData.Key(round(eye.x), round(eye.y), round(eye.z), round(mc.player.getYRot()), round(mc.player.getXRot()));
	}

	private static double round(double v) {
		return Math.round(v * 100) / 100.0;
	}

	public static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			recording = null;
			return;
		}
		tick++;
		if (recording != null && mc.screen == null) {
			if (++recTick >= recEvery) {
				recTick = 0;
				if (recording.keys.size() >= CameraData.MAX_KEYS) {
					recording = null;
					mc.player.displayClientMessage(Component.translatable("screen.bj_mapedit.cam_rec_full", CameraData.MAX_KEYS), true);
					return;
				}
				CameraData.Key k = here(mc);
				k.time = recEvery;
				k.ease = CameraData.EASE_LINEAR;
				recording.keys.add(k);
			}
			if (tick % 10 == 0) mc.player.displayClientMessage(Component.translatable("screen.bj_mapedit.cam_rec_on", recording.keys.size()), true);
		}
		if (shown == null || tick % 4 != 0) return;
		String json = shown.toJson();
		if (!json.equals(shownJson)) {
			shownJson = json;
			shownFrames = shown.totalTicks() <= CameraData.MAX_TICKS ? shown.bake() : List.of();
		}
		Vec3 me = mc.player.position();
		int stride = Math.max(2, shownFrames.size() / 500);
		for (int i = 0; i < shownFrames.size(); i += stride) {
			CameraData.Frame f = shownFrames.get(i);
			if (me.distanceToSqr(f.x(), f.y(), f.z()) > 96 * 96) continue;
			mc.level.addAlwaysVisibleParticle(PATH, true, f.x(), f.y(), f.z(), 0, 0, 0);
		}
		for (CameraData.Key k : shown.keys) {
			if (me.distanceToSqr(k.x, k.y, k.z) > 96 * 96) continue;
			mc.level.addAlwaysVisibleParticle(KEY, true, k.x, k.y, k.z, 0, 0, 0);
			Vec3 dir = Vec3.directionFromRotation((float) k.pitch, (float) k.yaw);
			for (int s = 1; s <= 4; s++) {
				double d = s * 0.3;
				mc.level.addAlwaysVisibleParticle(LOOK, true, k.x + dir.x * d, k.y + dir.y * d, k.z + dir.z * d, 0, 0, 0);
			}
		}
	}
}
