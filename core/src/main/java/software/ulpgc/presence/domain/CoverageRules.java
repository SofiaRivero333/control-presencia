package software.ulpgc.presence.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CoverageRules {
    public List<TimeRange> gaps(List<TimeRange> required, List<TimeRange> covered) {
        List<TimeRange> available = merge(covered);
        List<TimeRange> gaps = new ArrayList<>();
        for (TimeRange need : merge(required)) {
            Instant position = need.start();
            for (TimeRange observed : available) {
                TimeRange overlap = need.intersection(observed);
                if (overlap == null) continue;
                if (position.isBefore(overlap.start())) gaps.add(new TimeRange(position, overlap.start()));
                position = overlap.end();
            }
            if (position.isBefore(need.end())) gaps.add(new TimeRange(position, need.end()));
        }
        return List.copyOf(gaps);
    }

    private List<TimeRange> merge(List<TimeRange> ranges) {
        List<TimeRange> result = new ArrayList<>();
        for (TimeRange range : ranges.stream().sorted(Comparator.comparing(TimeRange::start)).toList()) {
            if (result.isEmpty() || result.getLast().end().isBefore(range.start())) {
                result.add(range);
            } else if (result.getLast().end().isBefore(range.end())) {
                TimeRange last = result.removeLast();
                result.add(new TimeRange(last.start(), range.end()));
            }
        }
        return result;
    }
}