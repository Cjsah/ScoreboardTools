package net.cjsah.scoretool.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

import java.util.List;
import java.util.function.Function;

public class ChatUtil {
    public static final Component PREFIX = Component.literal("[ScoreboardTool]").withStyle(ChatFormatting.DARK_AQUA);
    public static final Component SPLITTER = Component.empty()
        .append(PREFIX).append(" ")
        .append(Component.literal("==============================").withStyle(ChatFormatting.WHITE));

    public static final Component LIST_LINEBREAK = Component.literal("\n");
    public static final Component LIST_DELIMITER = Component.literal(", ").withStyle(ChatFormatting.WHITE);
    public static final Component LIST_PREFIX = Component.literal("[").withStyle(ChatFormatting.WHITE);
    public static final Component LIST_SUFFIX = Component.literal("]").withStyle(ChatFormatting.WHITE);

    public static final Component CHAT_ENABLE = Component.translatable("manageServer.resourcePack.enabled");
    public static final Component CHAT_DISABLE = Component.translatable("manageServer.resourcePack.disabled");

    public static final Component CHAT_ON = Component.translatable("options.on").withStyle(ChatFormatting.GREEN);
    public static final Component CHAT_OFF = Component.translatable("options.off").withStyle(ChatFormatting.RED);
    public static final Component CHAT_EMPTY = Component.translatable("message.scoretool.scheduler.empty").withStyle(ChatFormatting.GRAY);

    public static Component prefix(Component text) {
        return Component.empty().append(PREFIX).append(" ").append(text);
    }

    public static Component scoreObjectiveText(Objective objective, boolean selected) {
        return Component.literal(objective.getName()).withStyle(Style.EMPTY
            .applyFormat(selected ? ChatFormatting.AQUA : ChatFormatting.GREEN)
            .applyFormat(ChatFormatting.UNDERLINE)
            .withHoverEvent(ComponentUtil.createHoverEvent(HoverEvent.Action.SHOW_TEXT, objective.getDisplayName()))
        );
    }

    public static Component scoreSchedulerOn(DisplaySlot slot) {
        String command = "/scoreboard loop " + slot.getSerializedName() + " enable";
        return Component.literal("[▶]").withStyle(Style.EMPTY
            .applyFormat(ChatFormatting.GOLD)
            .withHoverEvent(ComponentUtil.createHoverEvent(HoverEvent.Action.SHOW_TEXT, CHAT_ENABLE))
            .withClickEvent(ComponentUtil.createClickEvent(ClickEvent.Action.RUN_COMMAND, command))
        );
    }

    public static Component scoreSchedulerOff(DisplaySlot slot) {
        String command = "/scoreboard loop " + slot.getSerializedName() + " disable";
        return Component.literal("[⏸]").withStyle(Style.EMPTY
            .applyFormat(ChatFormatting.GOLD)
            .withHoverEvent(ComponentUtil.createHoverEvent(HoverEvent.Action.SHOW_TEXT, CHAT_DISABLE))
            .withClickEvent(ComponentUtil.createClickEvent(ClickEvent.Action.RUN_COMMAND, command))
        );
    }

    public static Component remove(Component hoverText, String command) {
        return Component.literal("[\uD83D\uDDD1]").withStyle(Style.EMPTY
            .applyFormat(ChatFormatting.RED)
            .withHoverEvent(ComponentUtil.createHoverEvent(HoverEvent.Action.SHOW_TEXT, hoverText))
            .withClickEvent(ComponentUtil.createClickEvent(ClickEvent.Action.RUN_COMMAND, command))
        );
    }

    public static Component merge(List<Component> list) {
        return list(list, Function.identity(), LIST_LINEBREAK, null, null);
    }

    public static <T> Component list(List<T> list, Function<T, Component> factory) {
        return list(list, factory, LIST_DELIMITER, LIST_PREFIX, LIST_SUFFIX);
    }

    public static <T> Component list(List<T> list, Function<T, Component> factory, Component delimiter) {
        return list(list, factory, delimiter, null, null);
    }

    public static <T> Component list(List<T> list, Function<T, Component> factory, Component delimiter, Component prefix, Component suffix) {
        MutableComponent result = Component.empty();

        if (prefix != null) {
            result.append(prefix);
        }

        int lastIndex = list.size() - 1;
        for (int i = 0; i < list.size(); i++) {
            T node = list.get(i);
            Component component = factory.apply(node);
            result.append(component);

            if (i != lastIndex) {
                result.append(delimiter);
            }
        }

        if (suffix != null) {
            result.append(suffix);
        }

        return result;
    }
}
