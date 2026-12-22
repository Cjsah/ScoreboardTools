package net.cjsah.scoretool.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.cjsah.scoretool.data.ScoreType;
import net.cjsah.scoretool.data.ScoreboardScheduler;
import net.cjsah.scoretool.data.ScoreboardToolContext;
import net.cjsah.scoretool.data.record.DummyRecordType;
import net.cjsah.scoretool.data.record.IScoreMapper;
import net.cjsah.scoretool.fake.ScoreboardToolFake;
import net.cjsah.scoretool.mixin.ScoreboardCommandInvoker;
import net.cjsah.scoretool.util.ChatUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ComponentArgument;
import net.minecraft.commands.arguments.ObjectiveArgument;
import net.minecraft.commands.arguments.ScoreboardSlotArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

//#if MC < 260400
import net.minecraft.commands.CommandBuildContext;
//#endif

public class ScoreboardToolCommand {

    public static void registerCommand(ArgumentBuilder<CommandSourceStack, ?> builder) {
        builder
            .then(literal("loop")
                .executes(ScoreboardToolCommand::showLoops)
                .then(argument("slot", ScoreboardSlotArgument.displaySlot())
                    .executes(ScoreboardToolCommand::showLoop)
                    .then(literal("add")
                        .then(argument("objective", ObjectiveArgument.objective())
                            .executes(ScoreboardToolCommand::slotAppendObjective)))
                    .then(literal("remove")
                        .then(argument("objective", ObjectiveArgument.objective())
                            .executes(ScoreboardToolCommand::slotRemoveObjective)))
                    .then(literal("schedule")
                        .then(argument("schedule", IntegerArgumentType.integer(1))
                            .executes(ScoreboardToolCommand::slotSchedule)))
                    .then(literal("enable")
                        .executes(ScoreboardToolCommand::slotEnable))
                    .then(literal("disable")
                        .executes(ScoreboardToolCommand::slotDisable))
                    .then(literal("clear")
                        .executes(ScoreboardToolCommand::slotClear))
                ))
            .then(literal("fakePlayerScore")
                .executes(ScoreboardToolCommand::showFakePlayerStatus)
                .then(argument("enable", BoolArgumentType.bool())
                    .executes(ScoreboardToolCommand::changeFakePlayerScore)));
    }

    public static void registerCriteria(
        ArgumentBuilder<CommandSourceStack, ?> builder
        //#if MC < 260400
        , CommandBuildContext commandContext
        //#endif
    ) throws CommandSyntaxException {
        iteratorScore(
            builder,
            (node, scoreType, mapper) -> node
                .executes(context -> addObjective(context, scoreType, mapper, false))
                .then(argument("displayName", ComponentArgument.textComponent(
                        //#if MC < 260400
                        commandContext
                        //#endif
                    ))
                    .executes(context -> addObjective(context, scoreType, mapper, true))
                )
        );
    }

    public static void registerBindCommand(ArgumentBuilder<CommandSourceStack, ?> builder) throws CommandSyntaxException {
        RequiredArgumentBuilder<CommandSourceStack, String> bind = argument("objective", ObjectiveArgument.objective());
        iteratorScore(bind, (node, scoreType, mapper) ->
            node.executes(context -> bindObjective(context, scoreType, mapper))
        );

        builder
            .then(literal("bind").then(bind))
            .then(literal("unbind").then(argument("objective", ObjectiveArgument.objective())
                .executes(ScoreboardToolCommand::unbindObjective)));
    }

    private static void iteratorScore(ArgumentBuilder<CommandSourceStack, ?> builder, ScoreFunction<ArgumentBuilder<CommandSourceStack, ?>> consumer) throws CommandSyntaxException {
        for (ScoreType scoreType : ScoreType.values()) {
            ArgumentBuilder<CommandSourceStack, ?> node = literal(scoreType.getName());
            if (scoreType.getRecordType() == DummyRecordType.class) {
                consumer.accept(node, scoreType, DummyRecordType.DUMMY);
            } else {
                for (Enum<?> recordType : scoreType.getRecordType().getEnumConstants()) {
                    ArgumentBuilder<CommandSourceStack, ?> arg = literal(recordType.name());
                    consumer.accept(arg, scoreType, scoreType.getScoreMapper(recordType.ordinal()));
                    node.then(arg);
                }
            }
            builder.then(node);
        }
    }

    private static int showLoops(CommandContext<CommandSourceStack> context) {
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) context.getSource().getServer()).scoretool$getContext();
        Map<DisplaySlot, ScoreboardScheduler.SlotScheduler> slots = scoreContext.getScheduler().getSchedules();

        List<Component> components = new ArrayList<>(slots.size());
        for (Map.Entry<DisplaySlot, ScoreboardScheduler.SlotScheduler> entry : slots.entrySet()) {
            Component component = entry.getValue().label(entry.getKey(), true);
            components.add(component);
        }

        feedback(context, components);
        return slots.size();
    }

    private static int showLoop(CommandContext<CommandSourceStack> context) {
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) context.getSource().getServer()).scoretool$getContext();

        DisplaySlot slot = ScoreboardSlotArgument.getDisplaySlot(context, "slot");
        ScoreboardScheduler.SlotScheduler scheduler = scoreContext.getScheduler().getSchedules().get(slot);

        if (scheduler == null) {
            feedback(context, Component.translatable("message.scoretool.scheduler.not_exist"));
            return 0;
        }

        Component label = scheduler.label(slot, false);
        List<Component> messages = scheduler.message();
        List<Component> components = Stream.concat(Stream.of(label), messages.stream()).toList();

        feedback(context, components);
        return Command.SINGLE_SUCCESS;
    }

    private static int showFakePlayerStatus(CommandContext<CommandSourceStack> context) {
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) context.getSource().getServer()).scoretool$getContext();

        Component text = Component.translatable(
            "message.scoretool.fake_player",
            scoreContext.isCarpetBotScore() ? ChatUtil.CHAT_ENABLE : ChatUtil.CHAT_DISABLE
        );

        feedback(context, text);
        return Command.SINGLE_SUCCESS;
    }

    private static int slotAppendObjective(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return executeInternal(context, (internal, slot) -> {
            Objective objective = ObjectiveArgument.getObjective(context, "objective");
            boolean contains = internal.contains(slot, objective);
            String translate = "message.scoretool.scheduler.add";

            if (contains) translate += ".exist";
            else internal.add(slot, objective);

            feedback(context, Component.translatable(
                translate,
                objective.getFormattedDisplayName(),
                slot.getSerializedName()
            ));
        });
    }

    private static int slotRemoveObjective(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return executeInternal(context, (internal, slot) -> {
            Objective objective = ObjectiveArgument.getObjective(context, "objective");
            boolean contains = internal.contains(slot, objective);
            String translate = "message.scoretool.scheduler.remove";

            if (contains)internal.remove(slot, objective);
            else translate += ".not_exist";

            feedback(context, Component.translatable(
                translate,
                objective.getFormattedDisplayName(),
                slot.getSerializedName()
            ));
        });
    }

    private static int slotSchedule(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return executeInternal(context, (internal, slot) -> {
            int schedule = IntegerArgumentType.getInteger(context, "schedule");
            internal.setSchedule(slot, schedule);
            feedback(context, Component.translatable("message.scoretool.scheduler.schedule", slot.getSerializedName(), schedule));
        });
    }

    private static int slotEnable(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return executeInternal(context, (internal, slot) -> {
            internal.setEnable(slot, true);
            feedback(context, Component.translatable("message.scoretool.scheduler.enabled", slot.getSerializedName()));
        });
    }

    private static int slotDisable(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return executeInternal(context, (internal, slot) -> {
            internal.setEnable(slot, false);
            feedback(context, Component.translatable("message.scoretool.scheduler.disabled", slot.getSerializedName()));
        });
    }

    private static int slotClear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return executeInternal(context, (internal, slot) -> {
            internal.remove(slot);
            feedback(context, Component.translatable("message.scoretool.scheduler.cleared", slot.getSerializedName()));
        });
    }

    private static int changeFakePlayerScore(CommandContext<CommandSourceStack> context) {
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) context.getSource().getServer()).scoretool$getContext();
        boolean enabled = BoolArgumentType.getBool(context, "enable");
        scoreContext.setCarpetBotScore(enabled);

        MutableComponent status = Component.empty().append(enabled ? ChatUtil.CHAT_ENABLE : ChatUtil.CHAT_DISABLE).withStyle(ChatFormatting.GOLD);
        feedback(context, Component.translatable("message.scoretool.fake_player.change", status));
        return Command.SINGLE_SUCCESS;
    }

    private static int addObjective(CommandContext<CommandSourceStack> context, ScoreType type, IScoreMapper scoreMapper, boolean displayName)
    //#if MC >= 12105
    //$$ throws CommandSyntaxException
    //#endif
    {
        CommandSourceStack source = context.getSource();
        String name = StringArgumentType.getString(context, "objective");
        ObjectiveCriteria criteria = ObjectiveCriteria.DUMMY;
        Component component = displayName ?
            //#if MC < 12105
            ComponentArgument.getComponent(context, "displayName")
            //#else
            //$$ ComponentArgument.getResolvedComponent(context, "displayName")
            //#endif
            : Component.literal(name);
        int result = ScoreboardCommandInvoker.invokeAddObjective(source, name, criteria, component);
        if (result == 0) {
            return result;
        }
        Scoreboard scoreboard = source.getServer().getScoreboard();
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) source.getServer()).scoretool$getContext();
        Objective objective = scoreboard.getObjective(name);
        scoreContext.addScoreBind(objective, type, scoreMapper);
        return Command.SINGLE_SUCCESS;
    }

    public static void removeObjective(CommandSourceStack source, Objective objective) {
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) source.getServer()).scoretool$getContext();
        scoreContext.removeObjetive(objective);
    }

    private static int bindObjective(CommandContext<CommandSourceStack> context, ScoreType type, IScoreMapper scoreMapper) throws CommandSyntaxException {
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) context.getSource().getServer()).scoretool$getContext();
        Objective objective = ObjectiveArgument.getObjective(context, "objective");
        boolean contains = scoreContext.hasScoreBind(objective);
        String translate = "message.scoretool.bind";

        if (contains) translate += ".exist";
        else if (objective.getCriteria() != ObjectiveCriteria.DUMMY) translate += ".not_dummy";
        else scoreContext.addScoreBind(objective, type, scoreMapper);

        feedback(context, Component.translatable(translate, objective.getFormattedDisplayName(), type.getName()));
        return contains ? 0 : 1;
    }

    private static int unbindObjective(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) context.getSource().getServer()).scoretool$getContext();
        Objective objective = ObjectiveArgument.getObjective(context, "objective");
        boolean contains = scoreContext.hasScoreBind(objective);
        String translate = "message.scoretool.unbind";

        if (contains) scoreContext.removeObjetive(objective);
        else translate += ".not_exist";

        feedback(context, Component.translatable(translate, objective.getFormattedDisplayName()));
        return contains ? 1 : 0;
    }

    private static int executeInternal(CommandContext<CommandSourceStack> context, BiConsumer<ScoreboardScheduler, DisplaySlot> consumer) throws CommandSyntaxException {
        ScoreboardToolContext scoreContext = ((ScoreboardToolFake) context.getSource().getServer()).scoretool$getContext();
        DisplaySlot slot = ScoreboardSlotArgument.getDisplaySlot(context, "slot");
        consumer.accept(scoreContext.getScheduler(), slot);
        return Command.SINGLE_SUCCESS;
    }

    private static void feedback(CommandContext<CommandSourceStack> context, Component component) {
        feedback(context, List.of(component), false);
    }

    private static void feedback(CommandContext<CommandSourceStack> context, List<Component> components) {
        feedback(context, components, true);
    }

    private static void feedback(CommandContext<CommandSourceStack> context, List<Component> components, boolean showSplitter) {
        CommandSourceStack source = context.getSource();
        if (showSplitter) source.sendSystemMessage(ChatUtil.SPLITTER);
        components.forEach(msg -> source.sendSystemMessage(ChatUtil.prefix(msg)));
        if (showSplitter) source.sendSystemMessage(ChatUtil.SPLITTER);
    }

    @FunctionalInterface
    private interface BiConsumer<T, R> {
        void accept(T t, R r) throws CommandSyntaxException;
    }

    @FunctionalInterface
    private interface ScoreFunction<T> {
        void accept(T builder, ScoreType scoreType, IScoreMapper mapper) throws CommandSyntaxException;
    }
}
