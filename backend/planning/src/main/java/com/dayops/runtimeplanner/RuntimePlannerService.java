package com.dayops.runtimeplanner;

import com.dayops.model.TodayItem;
import java.util.List;

public interface RuntimePlannerService {

    /**
     * Builds the Today list: a few open steps spread across categories.
     *
     * @param availableMinutes optional time budget; null means no limit
     */
    List<TodayItem> today(String userId, Integer availableMinutes);
}
