package com.toktik;

import com.toktik.modules.user.model.User;
import com.toktik.modules.vms.model.Video;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SoftDeleteSchemaTest {

    @Test
    void userAndVideoModelsExposeIsDeletedField() {
        User user = new User();
        Video video = new Video();

        ReflectionTestUtils.setField(user, "isDeleted", 0);
        ReflectionTestUtils.setField(video, "isDeleted", 0);

        assertEquals(0, ReflectionTestUtils.getField(user, "isDeleted"));
        assertEquals(0, ReflectionTestUtils.getField(video, "isDeleted"));
    }

    @Test
    void runtimeSqlDefinesSoftDeleteColumns() throws Exception {
        String sql = Files.readString(Path.of("sql/toktik_new.sql"));

        assertTrue(sql.contains("`is_deleted` tinyint(4) NOT NULL DEFAULT '0'"));
        assertTrue(sql.contains("KEY `idx_user_deleted` (`user_id`,`is_deleted`)"));
    }
}
