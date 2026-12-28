package com.stockline.transfer;

import com.stockline.transfer.domain.TransferStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static com.stockline.transfer.domain.TransferStatus.APPROVED;
import static com.stockline.transfer.domain.TransferStatus.CANCELLED;
import static com.stockline.transfer.domain.TransferStatus.RECEIVED;
import static com.stockline.transfer.domain.TransferStatus.REJECTED;
import static com.stockline.transfer.domain.TransferStatus.REQUESTED;
import static com.stockline.transfer.domain.TransferStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

class TransferStatusTest {

    private static final Set<String> ALLOWED = Set.of(
            REQUESTED + ">" + APPROVED, REQUESTED + ">" + REJECTED, REQUESTED + ">" + CANCELLED,
            APPROVED + ">" + SHIPPED, APPROVED + ">" + CANCELLED,
            SHIPPED + ">" + RECEIVED);

    @ParameterizedTest
    @EnumSource(TransferStatus.class)
    void onlyTheSpecifiedTransitionsAreAllowed(TransferStatus from) {
        Set<String> actual = Arrays.stream(TransferStatus.values())
                .filter(from::canBecome).map(to -> from + ">" + to).collect(Collectors.toSet());
        Set<String> expected = ALLOWED.stream()
                .filter(t -> t.startsWith(from + ">")).collect(Collectors.toSet());
        assertThat(actual).isEqualTo(expected);
    }
}
