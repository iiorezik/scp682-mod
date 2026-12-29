package scp682.client;

import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import scp682.Scp682Entity;
import scp682.Scp682Mod;

public class Scp682Renderer extends EntityRenderer<Scp682Entity, Scp682RenderState> {
    private static final float SCALE = 7.0f / 4.2f; // размер модели
    private static final Identifier TEXTURE = Scp682Mod.id("textures/entity/scp682.png");
    private Mesh mesh;
    private float[][] skinned;
    private float[][] matrices;

    public Scp682Renderer(EntityRendererFactory.Context context) {
        super(context);
        this.shadowRadius = 1.7f;
    }

    @Override
    public Scp682RenderState createRenderState() {
        return new Scp682RenderState();
    }

    @Override
    public void updateRenderState(Scp682Entity entity, Scp682RenderState state, float tickDelta) {
        super.updateRenderState(entity, state, tickDelta);
        state.bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, entity.prevBodyYaw, entity.bodyYaw);
        float since = entity.age - entity.actionStart + tickDelta;
        float length = 0;
        if (entity.action == Scp682Entity.ATTACK) {
            state.animation = Mesh.ATTACK;
            length = 30;
        } else if (entity.action == Scp682Entity.ROAR) {
            state.animation = Mesh.ROAR;
            length = 100;
        } else if (entity.action == Scp682Entity.PAIN) {
            state.animation = Mesh.PAIN;
            length = 32;
        }
        if (since < length) {
            // атака в файле длиннее перезарядки, поэтому играем в 2 раза быстрее
            state.frame = state.animation == Mesh.ATTACK ? since * 2 : since;
        } else if (entity.moveSpeed > 0.015f) {
            state.animation = entity.moveSpeed > 0.14f ? Mesh.RUN : Mesh.WALK;
            state.frame = MathHelper.lerp(tickDelta, entity.prevWalkDistance, entity.walkDistance) * 14 / SCALE;
        } else {
            state.animation = Mesh.IDLE;
            state.frame = entity.age + tickDelta;
        }
    }

    @Override
    public Box getBoundingBox(Scp682Entity entity) {
        return super.getBoundingBox(entity).expand(4.0, 1.5, 4.0);
    }

    private Mesh mesh() {
        if (mesh == null) {
            try (InputStream in = MinecraftClient.getInstance().getResourceManager()
                    .open(Scp682Mod.id("mesh/scp682.bin"))) {
                mesh = Mesh.load(in);
                skinned = new float[mesh.pos.length][3];
                matrices = new float[mesh.bones][12];
            } catch (IOException e) {
                throw new IllegalStateException("SCP-682: не удалось загрузить модель", e);
            }
        }
        return mesh;
    }

    private void pose(Mesh m, int animation, float frame) {
        float[][][] frames = m.anims[animation];
        int a = Math.floorMod((int) frame, frames.length);
        int b = (a + 1) % frames.length;
        float t = frame - (int) frame;
        for (int i = 0; i < m.bones; i++)
            for (int k = 0; k < 12; k++)
                matrices[i][k] = MathHelper.lerp(t, frames[a][i][k], frames[b][i][k]);
        for (int i = 0; i < m.pos.length; i++) {
            float[] p = m.pos[i], out = skinned[i];
            out[0] = out[1] = out[2] = 0;
            for (int j = 0; j < 4; j++) {
                float w = m.weight[i][j];
                if (w == 0) continue;
                float[] x = matrices[m.bone[i][j]];
                for (int r = 0; r < 3; r++)
                    out[r] += w * (x[r * 4] * p[0] + x[r * 4 + 1] * p[1] + x[r * 4 + 2] * p[2] + x[r * 4 + 3]);
            }
        }
    }

    @Override
    public void render(Scp682RenderState state, MatrixStack stack, VertexConsumerProvider consumers, int light) {
        Mesh m = mesh();
        pose(m, state.animation, state.frame);
        stack.push();
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.bodyYaw));
        stack.scale(SCALE, SCALE, SCALE);
        MatrixStack.Entry entry = stack.peek();
        VertexConsumer buffer = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        // слой рисует четырёхугольники, поэтому третью вершину треугольника повторяем
        for (int i = 0; i < m.corner.length; i += 3) {
            vertex(buffer, entry, m, i, light);
            vertex(buffer, entry, m, i + 1, light);
            vertex(buffer, entry, m, i + 2, light);
            vertex(buffer, entry, m, i + 2, light);
        }
        stack.pop();
        super.render(state, stack, consumers, light);
    }

    private void vertex(VertexConsumer buffer, MatrixStack.Entry entry, Mesh m, int i, int light) {
        int index = m.corner[i];
        float[] p = skinned[index], n = m.normal[i];
        float[] x = matrices[m.bone[index][0]];
        float nx = x[0] * n[0] + x[1] * n[1] + x[2] * n[2];
        float ny = x[4] * n[0] + x[5] * n[1] + x[6] * n[2];
        float nz = x[8] * n[0] + x[9] * n[1] + x[10] * n[2];
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length == 0) length = 1;
        buffer.vertex(entry, p[0], p[1], p[2]).color(255, 255, 255, 255).texture(m.u[i], m.v[i])
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, nx / length, ny / length, nz / length);
    }
}
