package dev.voicesurvival.client;

import dev.voicesurvival.FinalNpcEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.OverlayTexture;
import com.mojang.blaze3d.systems.RenderSystem;

public final class FinalNpcRenderer extends LivingEntityRenderer<FinalNpcEntity, PlayerEntityModel<FinalNpcEntity>> {
    private static final Identifier SKIN=Identifier.of("voice_survival","textures/entity/npctrid.png");
    public FinalNpcRenderer(EntityRendererFactory.Context context){super(context,new ScenePlayerModel(context),.35f);}
    @Override public Identifier getTexture(FinalNpcEntity entity){return SKIN;}
    @Override protected boolean hasLabel(FinalNpcEntity entity){return false;}
    @Override public void render(FinalNpcEntity entity,float yaw,float tickDelta,MatrixStack matrices,VertexConsumerProvider vertices,int light){
        super.render(entity,yaw,tickDelta,matrices,vertices,light);
        if(entity.phase()==1){matrices.push();matrices.translate(.28,1.32,.08);matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(-18));matrices.scale(.42f,.42f,.42f);MinecraftClient.getInstance().getItemRenderer().renderItem(entity,new ItemStack(Items.POPPY),ModelTransformationMode.THIRD_PERSON_RIGHT_HAND,false,matrices,vertices,entity.getWorld(),light,OverlayTexture.DEFAULT_UV,entity.getId());matrices.pop();}
        if(entity.phase()>=2)renderBubble(entity,tickDelta,matrices,vertices,light);
    }
    private void renderBubble(FinalNpcEntity entity,float tickDelta,MatrixStack matrices,VertexConsumerProvider vertices,int light){
        String text="i love you baby";int width=MinecraftClient.getInstance().textRenderer.getWidth(text);float left=-width/2f-5,right=width/2f+5,top=-5,bottom=11;
        matrices.push();matrices.translate(0,2.38,0);matrices.multiply(dispatcher.getRotation());matrices.scale(-.025f,-.025f,.025f);matrices.translate(0,0,.5f);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.disableCull();RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferBuilder buffer=Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_FAN,VertexFormats.POSITION_COLOR);
        var matrix=matrices.peek().getPositionMatrix();buffer.vertex(matrix,0,3,0).color(255,255,255,238);
        roundedPerimeter(buffer,matrix,left,top,right,bottom,4);
        BufferRenderer.drawWithGlobalProgram(buffer.end());RenderSystem.enableCull();RenderSystem.disableBlend();
        MinecraftClient.getInstance().textRenderer.draw(Text.literal(text),left+5,-1,0xFF111111,true,matrix,vertices,net.minecraft.client.font.TextRenderer.TextLayerType.SEE_THROUGH,0,net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE);
        if(vertices instanceof VertexConsumerProvider.Immediate immediate)immediate.draw();
        matrices.pop();
    }
    private static void roundedPerimeter(VertexConsumer out,org.joml.Matrix4f m,float l,float t,float r,float b,float radius){
        float[][] centers={{r-radius,t+radius},{r-radius,b-radius},{l+radius,b-radius},{l+radius,t+radius}};
        float[] starts={-90,0,90,180};
        for(int c=0;c<4;c++){for(int i=0;i<=4;i++){double a=Math.toRadians(starts[c]+i*90.0/4);out.vertex(m,centers[c][0]+(float)Math.cos(a)*radius,centers[c][1]+(float)Math.sin(a)*radius,0).color(255,255,255,238);}if(c==1){out.vertex(m,4,b,0).color(255,255,255,238);out.vertex(m,0,b+5,0).color(255,255,255,238);out.vertex(m,-4,b,0).color(255,255,255,238);}}
        out.vertex(m,radius,t,0).color(255,255,255,238);
    }
    private static final class ScenePlayerModel extends PlayerEntityModel<FinalNpcEntity>{ScenePlayerModel(EntityRendererFactory.Context ctx){super(ctx.getPart(EntityModelLayers.PLAYER),false);}@Override public void setAngles(FinalNpcEntity e,float limbAngle,float limbDistance,float animationProgress,float headYaw,float headPitch){super.setAngles(e,limbAngle,limbDistance,animationProgress,headYaw,headPitch);if(e.phase()==1){rightArm.pitch=-1.05f;rightArm.yaw=-.48f;}}}
}
