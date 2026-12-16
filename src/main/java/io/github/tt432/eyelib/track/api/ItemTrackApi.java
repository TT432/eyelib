package io.github.tt432.eyelib.track.api;

import io.github.tt432.eyelib.track.EyelibTrack;
import io.github.tt432.eyelib.track.cache.ItemStackIdCache;
import io.github.tt432.eyelib.bridge.track.ItemTrackTagPort;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * ItemStack 追踪 ID 的获取与分配。
 *
 * @author TT432
 */
public final class ItemTrackApi {

    private ItemTrackApi() {
    }

    /**
     * 从 ItemStack NBT 中读取追踪 ID。
     *
     * @return 已分配 ID，或 {@code stack.hashCode()} 兜底
     */
    public static long getId(ItemStack stack) {
        Long id = ItemTrackTagPort.getLongOrNull(stack, EyelibTrack.TRACK_ID_KEY);
        return id != null ? id : (long) stack.hashCode();
    }

    /**
     * 读取或分配追踪 ID（仅服务端调用）。
     */
    public static long getOrAssignId(ItemStack stack, ServerLevel level) {
        Long id = ItemTrackTagPort.getLongOrNull(stack, EyelibTrack.TRACK_ID_KEY);
        if (id == null) {
            long freeId = ItemStackIdCache.getFreeId(level);
            ItemTrackTagPort.putLong(stack, EyelibTrack.TRACK_ID_KEY, freeId);
            return freeId;
        }
        return id;
    }

    /**
     * 同步时只比较实际写入的追踪 ID。两侧都未分配时相等，仅一侧已分配时不等。
     * 不使用 {@link #getId} 的临时哈希值，否则未追踪的物品副本也会触发更新。
     */
    public static boolean hasSameTrackId(ItemStack a, ItemStack b) {
        return Objects.equals(ItemTrackTagPort.getLongOrNull(a, EyelibTrack.TRACK_ID_KEY),
                ItemTrackTagPort.getLongOrNull(b, EyelibTrack.TRACK_ID_KEY));
    }

    /**
     * 从 ItemStack NBT 中移除追踪 ID。
     */
    public static void removeTrackId(ItemStack stack) {
        ItemTrackTagPort.remove(stack, EyelibTrack.TRACK_ID_KEY);
    }
}
