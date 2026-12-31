/*
 * Claims (https://github.com/Grabsky/Claims)
 *
 * Copyright (C) 2024  Grabsky <michal.czopek.foss@proton.me>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License v3 as published by
 * the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License v3 for more details.
 */
package cloud.grabsky.claims.configuration.adapter;

import cloud.grabsky.claims.claims.Claim;
import cloud.grabsky.claims.claims.ClaimManager;
import cloud.grabsky.claims.integrations.CraftEngineIntegration;
import cloud.grabsky.configuration.util.LazyInit;
import com.squareup.moshi.JsonAdapter;
import com.squareup.moshi.JsonDataException;
import com.squareup.moshi.JsonReader;
import com.squareup.moshi.JsonReader.Token;
import com.squareup.moshi.JsonWriter;
import com.squareup.moshi.Moshi;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.util.Set;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import static com.squareup.moshi.Types.getRawType;
import static java.util.Objects.requireNonNull;

@RequiredArgsConstructor(access = AccessLevel.PUBLIC)
public final class ClaimTypeAdapterFactory implements JsonAdapter.Factory {

    @Getter(AccessLevel.PUBLIC)
    private final ClaimManager claimManager;

    @Override
    public @Nullable JsonAdapter<Claim.Type> create(final @NotNull Type type, final @NotNull Set<? extends Annotation> annotations, final @NotNull Moshi moshi) {
        if (Claim.Type.class.isAssignableFrom(getRawType(type)) == false)
            return null;
        // ...
        final JsonAdapter<Material> adapterMaterial = moshi.adapter(Material.class);
        final JsonAdapter<ItemStack> adapterItemStack = moshi.adapter(ItemStack.class);
        final JsonAdapter<ItemStack[]> adapterUpgradeCost = moshi.adapter(ItemStack[].class).nullSafe();
        // ...
        return new JsonAdapter<>() {

            @Override
            public @NotNull Claim.Type fromJson(final @NotNull JsonReader in) throws IOException {
                in.beginObject();
                // ...
                final ClaimTypeInit init = new ClaimTypeInit();
                // ...
                while (in.hasNext() == true) {
                    final String nextName = in.nextName().toLowerCase();
                    switch (nextName) {
                        case "id" -> init.id = in.nextString();
                        case "radius" -> init.radius = in.nextInt();
                        case "block_item" -> init.blockItem = adapterItemStack.fromJson(in);
                        case "block_type" -> init.blockType = readBlockType(in, adapterMaterial);
                        case "upgrade" -> {
                            in.beginObject();
                            while (in.hasNext() == true) {
                                final String nextNextName = in.nextName().toLowerCase();
                                switch (nextNextName) {
                                    case "upgrade_button" -> init.upgradeButton = adapterItemStack.fromJson(in);
                                    case "upgrade_cost" -> init.upgradeCost = (in.peek() == Token.NULL) ? null : adapterUpgradeCost.fromJson(in);
                                    default -> throw new JsonDataException("Unexpected field at " + in.getPath() + ": " + nextNextName);
                                }
                            }
                            in.endObject();
                        }
                        default -> throw new JsonDataException("Unexpected field at " + in.getPath() + ": " + nextName);
                    }
                }
                in.endObject();
                // ...
                return init.init();
            }

            @Override
            public void toJson(final @NotNull JsonWriter out, final @Nullable Claim.Type value) throws IOException {
                throw new UnsupportedOperationException("NOT IMPLEMENTED");
            }

        };

    }

    private static @NotNull Claim.BlockType readBlockType(final @NotNull JsonReader in, final @NotNull JsonAdapter<Material> materialAdapter) throws IOException {
        final String path = in.getPath();
        final String value = in.nextString();
        // Reading the block ID when the CraftEngine prefix is present.
        final String craftEnginePrefix = "[craftengine] ";
        if (value.startsWith(craftEnginePrefix)) {
            final String id = value.substring(craftEnginePrefix.length()).strip();
            if (id.indexOf(':') <= 0 || NamespacedKey.fromString(id) == null)
                throw new JsonDataException("Expected a CraftEngine block type in the form \"[craftengine] namespace:block\" at " + path + " but found: " + value);
            // Rejecting blocks that are not defined. CraftEngine blocks are already loaded at this point.
            if (CraftEngineIntegration.isBlockDefined(id) == false)
                throw new JsonDataException("CraftEngine is not enabled or does not define block \"" + id + "\" at " + path);
            return new Claim.BlockType.CraftEngine(id);
        }
        // Resolving vanilla materials through the existing Material adapter.
        final Material material;
        try {
            material = materialAdapter.fromJsonValue(value);
        } catch (final JsonDataException exception) {
            throw new JsonDataException("Expected a vanilla block material at " + path + " but found: " + value, exception);
        }
        // Rejecting materials that cannot represent a placed claim block.
        if (material == null || material.isBlock() == false || material.isAir())
            throw new JsonDataException("Expected a non-air vanilla block material at " + path + " but found: " + value);
        return new Claim.BlockType.Vanilla(material);
    }

    public static final class ClaimTypeInit implements LazyInit<Claim.Type> {

        private @Nullable String id;
        private @Nullable Integer radius;
        private @Nullable ItemStack blockItem;
        private @Nullable Claim.BlockType blockType;
        private @Nullable ItemStack upgradeButton;
        private @Nullable ItemStack[] upgradeCost;

        @Override
        public Claim.Type init() throws IllegalStateException {
            if (blockItem == null)
                throw new JsonDataException("Missing block_item");
            if (blockType == null)
                throw new JsonDataException("Missing block_type");
            return new Claim.Type(
                    requireNonNull(id),
                    requireNonNull(radius),
                    blockItem,
                    blockType,
                    requireNonNull(upgradeButton),
                    upgradeCost
            );
        }

    }

}
