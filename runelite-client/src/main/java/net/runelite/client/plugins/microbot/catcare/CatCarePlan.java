package net.runelite.client.plugins.microbot.catcare;

/**
 * Decides what a kitten needs, without touching the game. A kitten grows only while it follows, for three hours. It
 * asks for food after 24 minutes and leaves at 30; it asks for attention after 18 minutes or more and leaves 14 later.
 * All of it is done well before that, so there are more than ten minutes to wait for a safe moment.
 */
final class CatCarePlan {
    enum Do { NOTHING, SET_DOWN, PICK_UP, FEED, PLAY, REFILL }

    private static final long MINUTE = 60_000;
    static final long FEED_AFTER = 16 * MINUTE;
    static final long FEED_LATE = 19 * MINUTE;
    static final long STROKE_AFTER = 15 * MINUTE;
    static final long STROKE_LATE = 20 * MINUTE;
    /** A ball of wool keeps it happy for 51 minutes. */
    static final long WOOL_AFTER = 42 * MINUTE;
    static final long WOOL_LATE = 50 * MINUTE;

    static final class View {
        /** In a fight, about to be, hurt, in the wilderness or in a cutscene: hands off, however late it is. */
        boolean danger;
        /** Walking, making something, or with a window or conversation open: only when it can't wait. */
        boolean busy;
        /** A window or conversation is open, which a click would close. */
        boolean window;
        boolean kittenFollows;
        /** Beside us, with nothing in between. Not on another roof, or still catching up. */
        boolean near;
        boolean kittenInBag;
        boolean grownCatFollows;
        /** This is a good time for it to walk along. */
        boolean mayFollow;
        /** Something is playing, so whether it walks along is up to us and not to the user. */
        boolean mayCollect;
        boolean fish;
        boolean room;
        /** On the ground in training, where a trip to the bank does no harm. */
        boolean mayRefill;
        /** It last played with wool, not just been stroked. */
        boolean wool;
        /** How long it has been following since. */
        long sinceFed;
        long sincePlayed;
    }

    private CatCarePlan() {
    }

    /** Longer after every failure in a row, so that it never keeps trying the same thing. */
    static long pause(int failures) {
        return failures == 0 ? 0 : 15_000L << Math.min(failures - 1, 3);
    }

    static Do next(View v) {
        if (v.danger || v.window) {
            return Do.NOTHING;
        }
        boolean late = v.sinceFed >= FEED_LATE || v.sincePlayed >= (v.wool ? WOOL_LATE : STROKE_LATE);
        if (v.busy && !(late && v.kittenFollows)) {
            return Do.NOTHING;
        }
        if (v.mayRefill && !v.fish && (v.kittenInBag || v.kittenFollows && !v.room)) {
            return Do.REFILL; // it is in the bag by then, unless that is full
        }
        if ((v.kittenFollows || v.grownCatFollows) && !v.near) {
            return Do.NOTHING; // clicking it would make us walk after it, or say that we can't get there
        }
        boolean collect = v.mayCollect && v.room;
        if (v.grownCatFollows) {
            return collect ? Do.PICK_UP : Do.NOTHING; // or it would become overgrown, which is of no use to Evil Dave
        }
        if (v.kittenFollows) {
            if (collect && (!v.mayFollow || !v.fish)) {
                return Do.PICK_UP; // it doesn't get hungry in the bag
            }
            if (v.fish && v.sinceFed >= FEED_AFTER) {
                return Do.FEED;
            }
            return v.sincePlayed >= (v.wool ? WOOL_AFTER : STROKE_AFTER) ? Do.PLAY : Do.NOTHING;
        }
        return v.kittenInBag && v.mayFollow && v.fish ? Do.SET_DOWN : Do.NOTHING;
    }
}
