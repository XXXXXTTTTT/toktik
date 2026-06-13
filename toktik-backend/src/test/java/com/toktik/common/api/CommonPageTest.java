package com.toktik.common.api;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommonPageTest {

    @Test
    void restPageUsesCeilingTotalPageWithoutAddingExtraPageWhenDivisible() {
        Page<String> page = new Page<>(1, 6, 12);

        CommonPage<String> result = CommonPage.restPage(page);

        assertEquals(2, result.getTotalPage());
    }

    @Test
    void restPageUsesOnePageWhenTotalIsLessThanPageSize() {
        Page<String> page = new Page<>(1, 6, 5);

        CommonPage<String> result = CommonPage.restPage(page);

        assertEquals(1, result.getTotalPage());
    }
}
