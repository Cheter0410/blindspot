package com.cheter0410.blindspot.client.cache;

import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.util.RandomSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything a block model render state holds, in a form that can be compared. Only used by the cache verification.
 * Goes through reflection because Fabric API adds a mesh to the state, and Blindspot doesn't depend on Fabric API.
 */
public final class FrameModelSnapshot {

    private FrameModelSnapshot() {
    }

    public static Map<String, Object> of(BlockModelRenderState state) {
        try {
            Map<String, Object> values = new LinkedHashMap<>();
            for (Field field : BlockModelRenderState.class.getDeclaredFields()) {
                // The random source is scratch space that is seeded again before every use.
                if (Modifier.isStatic(field.getModifiers()) || field.getType() == RandomSource.class) {
                    continue;
                }
                field.setAccessible(true);
                Object value = field.get(state);
                values.put(field.getName(), field.getName().contains("mesh") && value != null ? mesh(value) : value);
            }
            return values;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Can't read the block model render state", e);
        }
    }

    /** The vertex data of a mesh. The array behind it is usually longer than the part in use. */
    private static List<Integer> mesh(Object mesh) throws ReflectiveOperationException {
        for (Class<?> type = mesh.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getType() == int[].class && !Modifier.isStatic(field.getModifiers())) {
                    Field limit = type.getDeclaredField("limit");
                    field.setAccessible(true);
                    limit.setAccessible(true);
                    return Arrays.stream((int[]) field.get(mesh), 0, limit.getInt(mesh)).boxed().toList();
                }
            }
        }
        throw new NoSuchFieldException("vertex data of " + mesh.getClass());
    }
}
