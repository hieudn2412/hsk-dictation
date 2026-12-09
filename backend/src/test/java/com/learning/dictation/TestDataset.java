package com.learning.dictation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

final class TestDataset {
    static final String VISIBLE_ID = "HSK3_L1_TEST_Q01_T01";
    static final String SECOND_ID = "HSK3_L2_TEST_Q02_T01";
    static final String PENDING_ID = "HSK3_L2_TEST_Q03_T01";
    static final String ANSWER = "我今天去学校";

    private TestDataset() {}

    static Path create(String prefix) throws Exception {
        Path directory = Files.createTempDirectory(Path.of("target").toAbsolutePath(), prefix);
        Files.createDirectories(directory.resolve("audio"));
        ByteBuffer wav = ByteBuffer.allocate(32044).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes()).putInt(32036).put("WAVEfmt ".getBytes()).putInt(16)
                .putShort((short) 1).putShort((short) 1).putInt(16000).putInt(32000)
                .putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(32000);
        while (wav.hasRemaining()) wav.putShort((short) 1000);
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(wav.array()));
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode document = mapper.createObjectNode().put("lesson_count", 3);
        var rows = document.putArray("lessons");
        for (String id : new String[]{VISIBLE_ID, SECOND_ID, PENDING_ID}) {
            Files.write(directory.resolve("audio/" + id + ".wav"), wav.array());
            ObjectNode row = rows.addObject().put("id", id).put("transcript", ANSWER)
                    .put("pinyin", "wǒ jīn tiān qù xué xiào").put("audio_url", "audio/" + id + ".wav")
                    .put("length_band", "short").put("character_count", 6).put("speaker_id", "test")
                    .put("hsk_level", id.equals(VISIBLE_ID) ? 1 : 2).put("hsk_version", "3.0");
            row.putObject("audio").put("sha256", sha).put("duration_seconds", 1);
            row.putObject("review").put("status", id.equals(PENDING_ID) ? "pending" : "approved");
        }
        mapper.writeValue(directory.resolve("lessons.json").toFile(), document);
        return directory;
    }
}
