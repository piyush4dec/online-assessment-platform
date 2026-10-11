package com.chalknboard.result.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PageResultTest {

    @Test
    void slicesTheRequestedPage() {
        PageResult<Integer> page = PageResult.of(List.of(1, 2, 3, 4, 5), 1, 2);

        assertThat(page.items()).containsExactly(3, 4);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.total()).isEqualTo(5);
    }

    @Test
    void aPageBeyondTheEndIsEmpty() {
        PageResult<Integer> page = PageResult.of(List.of(1, 2), 5, 2);

        assertThat(page.items()).isEmpty();
        assertThat(page.total()).isEqualTo(2);
    }

    @Test
    void aNonPositiveSizeFallsBackToTwenty() {
        PageResult<Integer> page = PageResult.of(List.of(1, 2, 3), 0, 0);

        assertThat(page.size()).isEqualTo(20);
        assertThat(page.items()).containsExactly(1, 2, 3);
    }
}
