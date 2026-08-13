package bai1;

import java.time.Instant;

record Reading(int user,
               String source,
               int sequence,
               Instant timestamp) {
    double percentGrowth(Reading other) {
        if (user == 0) {
            return other.user == 0 ? 0.0 : 100.0;
        }
        return (double) (other.user - user) * 100.0 / user;
    }
}
