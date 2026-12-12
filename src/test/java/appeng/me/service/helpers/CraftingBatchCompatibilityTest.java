package appeng.me.service.helpers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.CraftingBatch;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.PatternPushResult;
import appeng.api.stacks.KeyCounter;

class CraftingBatchCompatibilityTest {
    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void singleCraftProvidersReceiveOneOffer(boolean accepts) {
        var provider = mock(ICraftingProvider.class, CALLS_REAL_METHODS);
        var pattern = mock(IPatternDetails.class);
        var batch = mock(CraftingBatch.class);
        var input = new KeyCounter[] { new KeyCounter() };
        when(batch.inputs()).thenReturn(input);
        when(provider.pushPattern(pattern, input)).thenReturn(accepts);

        assertEquals(accepts ? PatternPushResult.SUCCESS : PatternPushResult.REJECTED,
                provider.pushPatternBatch(pattern, batch));
        verify(provider).pushPattern(pattern, input);
        verify(batch).inputs();
        if (accepts) {
            verify(batch).accept();
        } else {
            verify(batch, never()).accept();
        }
    }
}
