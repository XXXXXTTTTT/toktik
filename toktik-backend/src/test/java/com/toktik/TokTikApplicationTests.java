package com.toktik;

import com.toktik.modules.vms.task.VideoLikesSyncTask;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

@SpringBootTest
public class TokTikApplicationTests {

    @MockBean
    private VideoLikesSyncTask videoLikesSyncTask;

    @Test
    public void contextLoads() {
    }

}
