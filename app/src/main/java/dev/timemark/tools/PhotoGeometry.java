package dev.timemark.tools;

final class PhotoGeometry {
    private PhotoGeometry() {}

    static int automaticQuarterTurns(int width, int height) {
        return (long) width * 3 == (long) height * 4 ? 1 : 0;
    }

    static int[] fitWithin(int width, int height, int maxEdge) {
        int longEdge = Math.max(width, height);
        if (longEdge <= maxEdge) {
            return new int[] {width, height};
        }
        return new int[] {
            Math.max(1, (int) Math.round((double) width * maxEdge / longEdge)),
            Math.max(1, (int) Math.round((double) height * maxEdge / longEdge))
        };
    }
}
