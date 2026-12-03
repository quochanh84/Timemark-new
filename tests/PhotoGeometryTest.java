package dev.timemark.tools;

import java.util.Arrays;

public final class PhotoGeometryTest {
    public static void main(String[] args) {
        expect(1, PhotoGeometry.automaticQuarterTurns(4000, 3000));
        expect(0, PhotoGeometry.automaticQuarterTurns(3000, 4000));
        expect(0, PhotoGeometry.automaticQuarterTurns(1920, 1080));
        expect(0, PhotoGeometry.automaticQuarterTurns(4096, 4096));
        expectSize(960, 720, PhotoGeometry.fitWithin(4000, 3000, 960));
        expectSize(2304, 3072, PhotoGeometry.fitWithin(3000, 4000, 3072));
        expectSize(3072, 3072, PhotoGeometry.fitWithin(8000, 8000, 3072));
        expectSize(1, 960, PhotoGeometry.fitWithin(1, 40000, 960));
        expectSize(640, 480, PhotoGeometry.fitWithin(640, 480, 960));
        System.out.println("PhotoGeometryTest: 9 cases passed");
    }

    private static void expect(int expected, int actual) {
        if (expected != actual) throw new AssertionError(expected + " != " + actual);
    }

    private static void expectSize(int width, int height, int[] actual) {
        if (!Arrays.equals(new int[] {width, height}, actual)) {
            throw new AssertionError(width + "x" + height + " != " + Arrays.toString(actual));
        }
    }
}
