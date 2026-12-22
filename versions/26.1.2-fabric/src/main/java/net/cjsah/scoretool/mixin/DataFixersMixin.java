package net.cjsah.scoretool.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.schemas.Schema;
import net.cjsah.scoretool.data.ScoreDataFixer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.filefix.FileFixerUpper;
import net.minecraft.util.filefix.fixes.PlayerStorageFileFix;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DataFixers.class)
public class DataFixersMixin {

    @WrapOperation(method = "addFixers", at = @At(value = "NEW", target = "(Lcom/mojang/datafixers/schemas/Schema;)Lnet/minecraft/util/filefix/fixes/PlayerStorageFileFix;"))
    private static PlayerStorageFileFix injectDataFixer(Schema schema, Operation<PlayerStorageFileFix> original, @Local(argsOnly = true) FileFixerUpper.Builder fileFixerUpper) {
        PlayerStorageFileFix object = original.call(schema);

        fileFixerUpper.addFixer(new ScoreDataFixer(schema));

        return object;
    }
}
