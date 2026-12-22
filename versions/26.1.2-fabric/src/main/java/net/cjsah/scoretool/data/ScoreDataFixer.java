package net.cjsah.scoretool.data;

import com.mojang.datafixers.schemas.Schema;
import net.minecraft.util.filefix.FileFix;
import net.minecraft.util.filefix.access.FileRelation;
import net.minecraft.util.filefix.operations.FileFixOperations;

import java.util.List;

public class ScoreDataFixer extends FileFix {

    public ScoreDataFixer(Schema schema) {
        super(schema);
    }

    @Override
    public void makeFixer() {
        this.addFileFixOperation(FileFixOperations.applyInFolders(FileRelation.DATA, List.of(
            FileFixOperations.move("scoreboard_tool_data.dat", "scoreboard_tools/scoreboard_tool_data.dat")
        )));
    }
}
