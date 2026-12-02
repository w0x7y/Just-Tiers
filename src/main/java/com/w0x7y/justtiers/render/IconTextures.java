package com.w0x7y.justtiers.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.w0x7y.justtiers.JustTiers;
import com.w0x7y.justtiers.render.model.PixelArt;
import com.w0x7y.justtiers.render.model.PixelArt.CompositeIcon;
import com.w0x7y.justtiers.render.model.PixelArt.Grid;
import com.w0x7y.justtiers.render.model.PixelArt.TextureRef;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/** Resolves item and composite textures for the Just-Tiers bitmap font. */
public final class IconTextures {

    public static Optional<InputStream> open(ResourceManager manager, Identifier textureId) throws IOException {
        if (!JustTiers.MOD_ID.equals(textureId.getNamespace())) {
            return Optional.empty();
        }
        String path = textureId.getPath();
        Grid icon;
        if (path.startsWith("textures/item/")) {
            Optional<Resource> item = manager.getResource(textureId)
                    .or(() -> manager.getResource(Identifier.withDefaultNamespace(path)));
            if (item.isEmpty()) {
                return Optional.empty();
            }
            icon = readGrid(item.get(), true);
        } else {
            Optional<CompositeIcon> composite = CompositeIcon.fromTexturePath(path);
            if (composite.isEmpty() || manager.getResource(textureId).isPresent()) {
                return Optional.empty();
            }
            icon = composite.get().compose(ref -> readGrid(manager, ref));
        }
        return Optional.of(new ByteArrayInputStream(PixelArt.encodePng(icon)));
    }

    private static Optional<Grid> readGrid(ResourceManager manager, TextureRef ref) throws IOException {
        Identifier id = Identifier.fromNamespaceAndPath(ref.namespace(), "textures/" + ref.path());
        Optional<Resource> resource = manager.getResource(id);
        if (resource.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(readGrid(resource.get(), ref.path().startsWith("item/")));
    }

    private static Grid readGrid(Resource resource, boolean itemTexture) throws IOException {
        try (InputStream in = resource.open();
             NativeImage image = NativeImage.read(in)) {
            int width = image.getWidth();
            // Vertically stacked item frames start with a square at the top of the sheet.
            int height = itemTexture ? Math.min(width, image.getHeight()) : image.getHeight();
            int[] argb = new int[width * height];
            for (int y = 0; y < height; y++) {
                int row = y * width;
                for (int x = 0; x < width; x++) {
                    argb[row + x] = image.getPixel(x, y);
                }
            }
            return new Grid(width, height, argb);
        }
    }

    private IconTextures() {
    }
}
