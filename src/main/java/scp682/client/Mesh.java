package scp682.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Модель из FBX: вершины с весами костей и запечённые кадры анимаций (20 к/с). */
final class Mesh {
    static final int IDLE = 0, WALK = 1, RUN = 2, ATTACK = 3, ROAR = 4, PAIN = 5;

    final float[][] pos, weight;
    final int[][] bone;
    final int[] corner;
    final float[] u, v;
    final float[][] normal;
    final float[][][][] anims; // анимация, кадр, кость, 12 чисел
    final int bones;

    private Mesh(DataInputStream in) throws IOException {
        int vertices = in.readInt(), corners = in.readInt();
        bones = in.readInt();
        pos = new float[vertices][3];
        weight = new float[vertices][4];
        bone = new int[vertices][4];
        for (int i = 0; i < vertices; i++) {
            for (int k = 0; k < 3; k++) pos[i][k] = in.readFloat();
            for (int k = 0; k < 4; k++) bone[i][k] = in.readByte();
            for (int k = 0; k < 4; k++) weight[i][k] = in.readFloat();
        }
        corner = new int[corners];
        u = new float[corners];
        v = new float[corners];
        normal = new float[corners][3];
        for (int i = 0; i < corners; i++) {
            corner[i] = in.readShort();
            u[i] = in.readFloat();
            v[i] = in.readFloat();
            for (int k = 0; k < 3; k++) normal[i][k] = in.readFloat();
        }
        anims = new float[in.readInt()][][][];
        for (int a = 0; a < anims.length; a++) {
            anims[a] = new float[in.readInt()][bones][12];
            for (float[][] frame : anims[a])
                for (float[] matrix : frame)
                    for (int k = 0; k < 12; k++) matrix[k] = in.readFloat();
        }
    }

    static Mesh load(InputStream stream) throws IOException {
        try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(stream))) {
            return new Mesh(in);
        }
    }
}
