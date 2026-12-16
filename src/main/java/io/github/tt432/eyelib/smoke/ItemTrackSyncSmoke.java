package io.github.tt432.eyelib.smoke;

import io.github.tt432.clientsmokeannotation.ClientSmoke;
import io.github.tt432.eyelib.bridge.track.ItemTrackTagPort;
import io.github.tt432.eyelib.track.EyelibTrack;
import io.github.tt432.eyelib.track.api.ItemTrackApi;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@ClientSmoke(description = "物品同步只比较已写入的追踪 ID，不比较渲染缓存的临时 ID", priority = 51)
public class ItemTrackSyncSmoke {
    public ItemTrackSyncSmoke() {
        var stack = new ItemStack(Items.STICK);
        var copy = stack.copy();
        if (!ItemTrackApi.hasSameTrackId(stack, copy)) {
            throw new AssertionError("未分配追踪 ID 的物品副本不应触发同步");
        }
        if (ItemTrackApi.getId(copy) != copy.hashCode()) {
            throw new AssertionError("渲染缓存仍需未追踪物品的临时 ID");
        }

        // 即使已分配的 ID 恰好等于另一份物品的临时 ID，也必须识别出追踪状态变化。
        ItemTrackTagPort.putLong(stack, EyelibTrack.TRACK_ID_KEY, copy.hashCode());
        if (ItemTrackApi.hasSameTrackId(stack, copy) || ItemTrackApi.hasSameTrackId(copy, stack)) {
            throw new AssertionError("只有一侧有追踪 ID 时应触发同步");
        }

        ItemTrackTagPort.putLong(stack, EyelibTrack.TRACK_ID_KEY, 1000L);
        ItemTrackTagPort.putLong(copy, EyelibTrack.TRACK_ID_KEY, 1000L);
        if (!ItemTrackApi.hasSameTrackId(stack, copy)) {
            throw new AssertionError("相同追踪 ID 应按数值相等");
        }
        ItemTrackTagPort.putLong(copy, EyelibTrack.TRACK_ID_KEY, 1001L);
        if (ItemTrackApi.hasSameTrackId(stack, copy)) {
            throw new AssertionError("追踪 ID 改变时应触发同步");
        }
        ItemTrackApi.removeTrackId(stack);
        ItemTrackApi.removeTrackId(copy);
        if (!ItemTrackApi.hasSameTrackId(stack, copy)) {
            throw new AssertionError("两侧移除追踪 ID 后应恢复相等");
        }
    }
}
