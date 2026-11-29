package com.localcanvas.app;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class GenerationComparisonPlanTest {
    @Test public void broadcastsSingleValueAndPreservesSeed() {
        List<GenerationComparisonPlan.Variant> plan = GenerationComparisonPlan.parse("12,20,30", "7", 42L);
        assertEquals(3, plan.size());
        assertEquals(20, plan.get(1).steps);
        assertEquals(7f, plan.get(2).cfg, 0.001f);
        assertEquals(42L, plan.get(0).seed);
    }

    @Test public void buildsCartesianStepsCfgAndSeedAxes() {
        List<GenerationComparisonPlan.Variant> plan = GenerationComparisonPlan.parseCartesian("12,20", "6,7", "1,2", 32);
        assertEquals(8, plan.size());
        assertEquals(20, plan.get(6).steps);
        assertEquals(7f, plan.get(6).cfg, 0.001f);
        assertEquals(1L, plan.get(6).seed);
    }

    @Test public void acceptsDifferentAxisLengthsAsCartesianAxes() {
        assertEquals(6, GenerationComparisonPlan.parse("12,20", "6,7,8", -1L).size());
    }

    @Test public void rejectsOutOfRangeValues() {
        assertThrows(IllegalArgumentException.class,
                () -> GenerationComparisonPlan.parse("0", "7", -1L));
        assertThrows(IllegalArgumentException.class,
                () -> GenerationComparisonPlan.parse("20", "31", -1L));
        assertThrows(IllegalArgumentException.class,
                () -> GenerationComparisonPlan.parseCartesian("12,20", "6,7", "1,2", 4));
    }
}
