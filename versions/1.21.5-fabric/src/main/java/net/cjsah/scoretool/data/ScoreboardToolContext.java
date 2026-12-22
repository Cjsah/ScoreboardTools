package net.cjsah.scoretool.data;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import net.cjsah.scoretool.data.record.IScoreMapper;
import net.cjsah.scoretool.fake.ScoreboardToolFake;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public class ScoreboardToolContext {
    public static final Class<?> CARPET_PLAYER_CLASS;
    public static final SavedDataType<ScoreboardToolSaveData> TYPE = new SavedDataType<>(
        "scoreboard_tool_data", context ->
        ((ScoreboardToolFake) context.levelOrThrow().getServer()).scoretool$getContext().createData(),
        context -> {
            ScoreboardToolContext scoreContext = ((ScoreboardToolFake) context.levelOrThrow().getServer()).scoretool$getContext();
            return ScoreboardToolSaveData.Packed.CODEC.xmap(scoreContext::createData, ScoreboardToolSaveData::pack);
        }, DataFixTypes.SAVED_DATA_SCOREBOARD
    );

    private final ServerScoreboard scoreboard;
    private final Table<ScoreType, Objective, IScoreMapper> scores = HashBasedTable.create();
    private final ScoreboardScheduler scheduler;
    private final List<Runnable> dirtyListeners = new ArrayList<>();
    private boolean carpetBotScore = true;

    public ScoreboardToolContext(ServerScoreboard scoreboard) {
        this.scoreboard = scoreboard;
        this.scheduler = new ScoreboardScheduler(scoreboard, this);
    }

    public void setCarpetBotScore(boolean carpetBotScore) {
        this.carpetBotScore = carpetBotScore;
    }

    public boolean isCarpetBotScore() {
        return this.carpetBotScore;
    }

    public boolean canScore(Player player) {
        return this.carpetBotScore || CARPET_PLAYER_CLASS == null || !CARPET_PLAYER_CLASS.isInstance(player);
    }

    public void addScore(Player player, ScoreType scoreType) {
        if (!this.canScore(player)) return;
        ServerScoreboard scoreboard = player.level().getServer().getScoreboard();
        Map<Objective, IScoreMapper> row = this.scores.row(scoreType);
        row.keySet().forEach(it -> scoreboard.getOrCreatePlayerScore(player, it, true).increment());
    }

    public void setOriginScore(Player player, ScoreType scoreType, int score) {
        if (!this.canScore(player)) return;
        ServerScoreboard scoreboard = player.level().getServer().getScoreboard();
        Map<Objective, IScoreMapper> row = this.scores.row(scoreType);
        row.forEach((objective, scoreMapper) ->
            scoreboard.getOrCreatePlayerScore(player, objective, true).set(scoreMapper.mapValue(score)));
    }

    public void clearScoreBinds() {
        this.scores.clear();
        this.setDirty();
    }

    public boolean hasScoreBind(Objective objective) {
        return this.scores.containsColumn(objective);
    }

    public void addScoreBind(String name, ScoreType type, IScoreMapper scoreMapper) {
        Objective objective = this.scoreboard.getObjective(name);
        if (objective == null) return;
        this.scores.put(type, objective, scoreMapper);
    }

    public void addScoreBind(Objective objective, ScoreType type, IScoreMapper scoreMapper) {
        this.scores.put(type, objective, scoreMapper);
        this.setDirty();
    }

    public void saveScoreBind(Consumer<Table.Cell<ScoreType, Objective, IScoreMapper>> saver) {
        for (Table.Cell<ScoreType, Objective, IScoreMapper> cell : this.scores.cellSet()) {
            saver.accept(cell);
        }
    }

    public void removeScoreBind(ScoreType scoreType, Objective objective) {
        this.scores.remove(scoreType, objective);
        this.setDirty();
    }

    public void removeObjetive(Objective objective) {
        Map<ScoreType, IScoreMapper> column = this.scores.column(objective);

        for (ScoreType type : column.keySet()) {
            this.scores.remove(type, objective);
        }

        for (DisplaySlot slot : DisplaySlot.values()) {
            this.scheduler.remove(slot, objective);
        }
    }

    public void initScoreScheduler(DisplaySlot slot, List<String> objectiveNames, int schedule, int internal, int index, boolean enable) {
        List<Objective> objectives = objectiveNames.stream()
            .map(this.scoreboard::getObjective)
            .filter(Objects::nonNull)
            .toList();
        this.scheduler.initScoreScheduler(slot, objectives, schedule, internal, index, enable);
        this.setDirty();
    }

    public void saveScoreScheduler(Consumer<ScoreboardScheduler.SlotScheduler> saver) {
        for (ScoreboardScheduler.SlotScheduler schedule : this.scheduler.getSchedules().values()) {
            saver.accept(schedule);
        }
    }

    public ScoreboardScheduler getScheduler() {
        return this.scheduler;
    }

    public void addDirtyListener(Runnable runnable) {
        this.dirtyListeners.add(runnable);
    }

    protected void setDirty() {
        for (Runnable runnable : this.dirtyListeners) {
            runnable.run();
        }
    }

    private ScoreboardToolSaveData createData() {
        ScoreboardToolSaveData data = new ScoreboardToolSaveData(this);
        this.addDirtyListener(data::setDirty);
        return data;
    }

    private ScoreboardToolSaveData createData(ScoreboardToolSaveData.Packed packed) {
        ScoreboardToolSaveData data = this.createData();
        data.load(packed);
        return data;
    }

    static {
        Class<?> clazz;
        try {
            clazz = Class.forName("carpet.patches.EntityPlayerMPFake");
        } catch (ClassNotFoundException e) {
            clazz = null;
        }
        CARPET_PLAYER_CLASS = clazz;
    }
}
