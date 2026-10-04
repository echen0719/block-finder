package echen0719.blockfinder.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import com.mojang.blaze3d.platform.InputConstants;

import java.io.File;
import java.util.List;
import java.util.ArrayList;

import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import echen0719.blockfinder.screens.HUDInfo;
import echen0719.blockfinder.screens.menuScreen;
import echen0719.blockfinder.screens.blockConfig;

public class BlockFinderClient implements ClientModInitializer {
	public static menuScreen mainScreen;
	public static boolean hudRegistered = false;
	private static boolean renderingEnabled = true;

	private static final String category = "key.categories.blockfinder";
	public static KeyMapping scanKey = new KeyMapping(
		"key.blockfinder.scan", 
		InputConstants.Type.KEYSYM, 
		GLFW.GLFW_KEY_V,
		category
	);
	public static KeyMapping toggleRenderKey = new KeyMapping(
		"key.blockfinder.togglerender",
		InputConstants.Type.KEYSYM,
		GLFW.GLFW_KEY_Z,
		category
	);

	@Override
	public void onInitializeClient() {
		ClientHooks.setShowHUD(BlockFinderClient::showHUD);
		File gameDir = Minecraft.getInstance().gameDirectory;
        File folder = new File(gameDir, "blockfinder");

		if (!folder.exists()) {
        	folder.mkdirs();
    	}

		scanKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.blockfinder.scan", 
			InputConstants.Type.KEYSYM, 
			GLFW.GLFW_KEY_V,
			category
		));

		toggleRenderKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.blockfinder.togglerender",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_Z,
			category
		));

		// runs every tick or 20x/s
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (scanKey.consumeClick()) {
				mainScreen = new menuScreen();
				client.setScreen(mainScreen);
			}

			while (toggleRenderKey.consumeClick()) {
				renderingEnabled = !renderingEnabled;
			}

			if (BlockScanner.autoRescan && BlockScanner.autoRescanReady && client.player != null &&
			!BlockScanner.isScanning && BlockScanner.lastPlayerCenter != null) {
				BlockPos currentPos = client.player.blockPosition();
				
				// check to make sure coords changed before scanning
				if (!currentPos.equals(BlockScanner.lastPlayerCenter)) {
					// get values to scan
					for (blockConfig config : menuScreen.getActivePool()) {
						try {
							int radius = Integer.parseInt(config.radius.trim());
							int minY = Integer.parseInt(config.minY.trim());
							int maxY = Integer.parseInt(config.maxY.trim());

							if (minY <= -64 || minY > 320) minY = -64;
							if (maxY <= -64 || maxY > 320) maxY = 319;

							BlockScanner.scan(radius, config.block, minY, maxY);
						} 
						catch (NumberFormatException e) {
							// System.out.println("Bruh");
						}
            		}
				}
			} // don't know if this will lag yet
		});

		WorldRenderEvents.LAST.register(context -> { // runs every frame
			if (!renderingEnabled) return;
			Minecraft client = Minecraft.getInstance();

			if (BlockScanner.foundBlocks != null) {
				int renderDistance = client.options.getEffectiveRenderDistance();

				BlockPos playerPos = client.player.blockPosition();
        		int playerChunkX = playerPos.getX() >> 4;
        		int playerChunkZ = playerPos.getZ() >> 4;

				for (blockConfig config : menuScreen.getActivePool()) {
					if (!config.renderEnabled) continue;
					
					List<BlockPos> positions = BlockScanner.foundBlocks.get(config.block);
        			if (positions == null) continue;

					List<BlockPos> visiblePositions = new ArrayList<>();
					synchronized (positions) {
						for (BlockPos position : positions) {
							int blockChunkX = position.getX() >> 4;
							int blockChunkZ = position.getZ() >> 4;

							if (Math.abs(blockChunkX - playerChunkX) <= renderDistance && 
							Math.abs(blockChunkZ - playerChunkZ) <= renderDistance) { // absolute peakness
								visiblePositions.add(position);
							}
						}
					} // prevents ConcurrentModificationException

					if (!visiblePositions.isEmpty()) {
						BlockDrawer.drawOutline(context.matrixStack(), visiblePositions, config.color);

						if (config.drawTracer) {
							BlockDrawer.drawTracerLines(context.matrixStack(), visiblePositions, config.color);
						}
					}
				}
            }
		});
	}

	public static void showHUD() {
		if (!hudRegistered) {
			HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
                HUDInfo.render(drawContext, menuScreen.getActivePool());
            });
				
			hudRegistered = true;
    	}
	}
}