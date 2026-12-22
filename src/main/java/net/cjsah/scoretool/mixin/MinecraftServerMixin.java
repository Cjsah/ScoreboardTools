package net.cjsah.scoretool.mixin;

import com.mojang.datafixers.DataFixer;
import net.cjsah.scoretool.data.ScoreboardToolContext;
import net.cjsah.scoretool.fake.ScoreboardToolFake;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.Services;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.Proxy;
import java.util.function.BooleanSupplier;

//#if MC >= 12109
//$$ import net.minecraft.server.level.progress.LevelLoadListener;
//#else
import net.minecraft.server.level.progress.ChunkProgressListenerFactory;
//#endif

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin implements ScoreboardToolFake {

    @Unique
    private ScoreboardToolContext scoretool$scoreboardContext;

    @Shadow
    public abstract ServerScoreboard getScoreboard();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void init(
        Thread thread,
        LevelStorageSource.LevelStorageAccess levelStorageAccess,
        PackRepository packRepository,
        WorldStem worldStem,
        Proxy proxy,
        DataFixer dataFixer,
        Services services,
        //#if MC >= 12109
        //$$ LevelLoadListener levelLoadListener,
        //#else
        ChunkProgressListenerFactory chunkProgressListenerFactory,
        //#endif
        CallbackInfo ci
    ) {
        this.scoretool$scoreboardContext = new ScoreboardToolContext(this.getScoreboard());
    }

    @Inject(method = "readScoreboard", at = @At("RETURN"))
    private void injectSaveData(DimensionDataStorage savedDataStorage, CallbackInfo ci) {
        //#if MC >= 12105
        //$$ savedDataStorage.computeIfAbsent(ScoreboardToolContext.TYPE);
        //#else
        savedDataStorage.computeIfAbsent(this.scoretool$scoreboardContext.dataFactory(), "scoreboard_tool_data");
        //#endif
    }

    @Inject(
        method = "tickChildren",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V",
            ordinal = 0
        )
    )
    private void scoreboardTick(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        this.scoretool$scoreboardContext.getScheduler().tick();
    }

    @Override
    public ScoreboardToolContext scoretool$getContext() {
        return this.scoretool$scoreboardContext;
    }
}
