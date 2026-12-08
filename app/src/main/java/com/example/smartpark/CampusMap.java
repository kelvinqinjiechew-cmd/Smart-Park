package com.example.smartpark;

public class CampusMap {

    private static final double[][] CONTROL_POINTS = {
            {510, 345, 4.340754, 101.137626},   // Dewan Tun Dr Ling Liong Sik
            {800, 790, 4.335536, 101.141101},   // Heritage Hall
            {1005, 392, 4.339741, 101.143066},  // Library
    };

    private static final double[] LAT_COEFFICIENTS = solve(2);
    private static final double[] LON_COEFFICIENTS = solve(3);

    public static double latitude(double x, double y) {
        return LAT_COEFFICIENTS[0] + LAT_COEFFICIENTS[1] * x + LAT_COEFFICIENTS[2] * y;
    }

    public static double longitude(double x, double y) {
        return LON_COEFFICIENTS[0] + LON_COEFFICIENTS[1] * x + LON_COEFFICIENTS[2] * y;
    }

    private static double[] solve(int valueColumn) {

        double[][] m = new double[3][3];

        for (int i = 0; i < 3; i++) {
            m[i][0] = 1;
            m[i][1] = CONTROL_POINTS[i][0];
            m[i][2] = CONTROL_POINTS[i][1];
        }

        double det = determinant(m);

        double[] result = new double[3];

        for (int column = 0; column < 3; column++) {

            double[][] copy = new double[3][3];

            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    copy[i][j] = (j == column) ? CONTROL_POINTS[i][valueColumn] : m[i][j];
                }
            }

            result[column] = determinant(copy) / det;
        }

        return result;
    }

    private static double determinant(double[][] m) {

        return m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1])
                - m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
                + m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);
    }
}
