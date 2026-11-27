package com.dayops.timeline;

import com.dayops.model.Timeline;
/** Public API of the timeline module. */
public interface TimelineService {

    /** The viewer's own goals plus whatever each peer lets the viewer see. */
    Timeline timelineFor(String viewerId);
}
