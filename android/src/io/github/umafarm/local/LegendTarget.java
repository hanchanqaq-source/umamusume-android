package io.github.umafarm.local;

/** One locally named costume. No race action or ticket consumption is exposed. */
final class LegendTarget {
    static final long FRESH_MS = 120_000L;
    enum Verdict { UNCERTAIN, UNBOUND, DIFFERENT, MATCH }

    static final class Frame {
        final String name, course, portrait, fragment;

        Frame(String name, String course, String portrait, String fragment) {
            this.name = name;
            this.course = course;
            this.portrait = portrait;
            this.fragment = fragment;
        }

        boolean valid() {
            return name != null && name.matches("[一-鿿ぁ-ヿ][一-鿿ぁ-ヿA-Za-z0-9·]{1,17}") &&
                    course != null && course.matches("[一-鿿]{2,10}(草地|泥地|沙地)[1-4][0-9]{3}m"
                            + "[(][一-鿿]{2,5}[)][一-鿿·・]{1,8}") &&
                    portrait != null && portrait.matches("[0-9a-f]{64}") &&
                    fragment != null && fragment.matches("[0-9a-f]{64}") && !portrait.equals(fragment);
        }

        private boolean same(Frame other) {
            return name.equals(other.name) && course.equals(other.course) &&
                    portrait.equals(other.portrait) && fragment.equals(other.fragment);
        }
    }

    final String label;
    final Frame sample;

    private LegendTarget(String label, Frame sample) {
        this.label = label;
        this.sample = sample;
    }

    static LegendTarget bind(String label, Frame sample) {
        String clean = cleanLabel(label);
        if (clean.isEmpty() || sample == null || !sample.valid()) return null;
        return new LegendTarget(clean, sample);
    }

    static String cleanLabel(String label) {
        if (label == null || label.matches("(?s).*\\p{C}.*")) return "";
        String clean = label.replace('　', ' ').trim();
        return clean.length() > 32 ? "" : clean;
    }

    static boolean fresh(long captured, long now) {
        return captured >= 0 && now >= captured && now - captured < FRESH_MS;
    }

    // Local first-time comparison only. A preview never authorises a race.
    static boolean reviewable(long at,long now,String selected,String label,Frame frame,String button) {
        return at>0 && now>=at && DailyChecklist.day(at)==DailyChecklist.day(now) &&
                selected!=null && selected.equals(label) && frame!=null && frame.valid() &&
                selected.startsWith(frame.name+"［") && button!=null && button.matches("[0-9a-f]{64}");
    }

    // A temporary approval never writes a remembered target. The separate day
    // ledger still reserves the ticket before any gesture can be dispatched.
    static final class Today {
        final long at;
        final LegendTarget target;
        final String button;
        Today(long at,LegendTarget target,String button) {
            this.at=at;this.target=target;this.button=button;
        }
        boolean valid(long now,String label,Frame frame,String currentButton) {
            return target!=null && reviewable(at,now,label,target.label,frame,currentButton)
                    && currentButton.equals(button) && target.sample.same(frame);
        }
    }

    // The capture service separately verifies increasing frame times and foreground.
    static Verdict compare(LegendTarget target, Frame first, Frame second) {
        if (first == null || second == null || first == second || !first.valid() || !second.valid() ||
                !first.same(second)) return Verdict.UNCERTAIN;
        if (target == null) return Verdict.UNBOUND;
        return target.sample.same(second) ? Verdict.MATCH : Verdict.DIFFERENT;
    }
}
