package com.stockline.inventory;

import com.stockline.inventory.domain.StockLevel;
import com.stockline.inventory.domain.StockLevelId;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockLevelTest {

    private final StockLevel level = new StockLevel(new StockLevelId(1L, 1L), 5);

    @Test
    void canGoDownToZeroButNotBelow() {
        level.apply(-5);
        assertThat(level.getQuantity()).isZero();
        assertThatThrownBy(() -> level.apply(-1)).isInstanceOf(IllegalStateException.class);
        assertThat(level.getQuantity()).isZero();
    }

    @Test
    void overflowIsRefusedInsteadOfBecomingNegative() {
        assertThatThrownBy(() -> level.apply(Long.MAX_VALUE)).isInstanceOf(ArithmeticException.class);
    }
}
