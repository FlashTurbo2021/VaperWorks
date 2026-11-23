package com.createfly.vaporworks.client;
import com.createfly.vaporworks.clientonly.mixin.PhoneGuiAccessor;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
/** Rigid panel rotating about its rear hinge, projected through a perspective camera. */
final class LaptopLid {
 private static final Identifier WALL=Identifier.fromNamespaceAndPath("vaporworks","textures/gui/desktop/aurora.png");
 static void draw(GuiGraphicsExtractor g,int x,int hinge,float progress,int color,boolean opening,boolean expanded){
  double travel=expanded?110:62.4;
  double angle=Math.toRadians(travel*Math.clamp(progress,0,1)),view=Math.toRadians(expanded?34.4:82);
  double length=475/-Math.cos(Math.toRadians(travel)+view),finalDepth=length*Math.sin(Math.toRadians(travel)+view);
  boolean front=Math.cos(angle+view)<0;
  panel(g,x,hinge,angle,view,length,finalDepth,-7,0,767,482,color,null,opening);
  panel(g,x,hinge,angle,view,length,finalDepth,-7,482,767,486,0xff23272b,null,opening);
  // The inner screen is visible only after the lid has rotated past edge-on.
  if(front&&!opening)panel(g,x,hinge,angle,view,length,finalDepth,0,35,760,475,0xffffffff,WALL,opening);
 }
 private static void panel(GuiGraphicsExtractor g,int x,int hinge,double angle,double view,double length,double finalDepth,float x1,float d1,float x2,float d2,int color,Identifier image,boolean opening){
  var pose=new Matrix3x2f(g.pose());var state=((PhoneGuiAccessor)g).vaporworks$state();
  var texture=image==null?null:Minecraft.getInstance().getTextureManager().getTexture(image);
  TextureSetup setup=texture==null?TextureSetup.noTexture():TextureSetup.singleTexture(texture.getTextureView(),texture.getSampler());
  // Subdivide the panel to keep texture interpolation correct under perspective.
  for(int strip=0;strip<24;strip++){
   float a=d1+(d2-d1)*strip/24,b=d1+(d2-d1)*(strip+1)/24;
   float[][] vertices=new float[4][];float[] xs={x1,x1,x2,x2},ds={a,b,b,a};
   float minX=Float.MAX_VALUE,minY=minX,maxX=-minX,maxY=-minX;
   for(int i=0;i<4;i++){
    double t=ds[i]/482d,depth=length*t*Math.sin(angle+view),perspective=(2400-finalDepth*t)/(2400-depth);
    var point=pose.transformPosition(new Vector2f((float)(x+380+(xs[i]-380)*perspective),(float)(hinge+length*t*Math.cos(angle+view)*perspective)));
    vertices[i]=new float[]{point.x,point.y,(xs[i]-x1)/(x2-x1),1-(ds[i]-d1)/(d2-d1)};
    minX=Math.min(minX,point.x);maxX=Math.max(maxX,point.x);minY=Math.min(minY,point.y);maxY=Math.max(maxY,point.y);
   }
   var bounds=new ScreenRectangle((int)Math.floor(minX),(int)Math.floor(minY),Math.max(1,(int)Math.ceil(maxX-minX)),Math.max(1,(int)Math.ceil(maxY-minY)));
   state.addGuiElement(new GuiElementRenderState(){
    public com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline(){return image==null?RenderPipelines.GUI:RenderPipelines.GUI_TEXTURED;}
    public TextureSetup textureSetup(){return setup;}
    public ScreenRectangle scissorArea(){return null;}
    public ScreenRectangle bounds(){return bounds;}
    public void buildVertices(VertexConsumer c){for(int i=0;i<(opening?8:4);i++){var v=vertices[i<4?i:7-i];var vertex=c.addVertex(v[0],v[1],0).setColor(color);if(image!=null)vertex.setUv(v[2],v[3]);}}
   });
  }
 }
 static void screen(GuiGraphicsExtractor target,net.minecraft.client.renderer.state.gui.GuiRenderState source,int x,int top,float progress,boolean expanded){
  double travel=expanded?110:62.4;
  double angle=Math.toRadians(travel*progress),view=Math.toRadians(expanded?34.4:82);
  if(Math.cos(angle+view)>=0)return;
  double length=475/-Math.cos(Math.toRadians(travel)+view),finalDepth=length*Math.sin(Math.toRadians(travel)+view);
  var pose=new Matrix3x2f(target.pose());
  java.util.function.BiFunction<Float,Float,Vector2f> project=(px,py)->{
   double t=(top+475-py)/475d,depth=length*t*Math.sin(angle+view),scale=(2400-finalDepth*t)/(2400-depth);
   return pose.transformPosition(new Vector2f((float)(x+380+(px-x-380)*scale),(float)(top+475+length*t*Math.cos(angle+view)*scale)));
  };
  var output=((PhoneGuiAccessor)target).vaporworks$state();
  source.forEachElement(element->{
   var box=element.bounds();if(box==null)return;
   float minX=Float.MAX_VALUE,minY=minX,maxX=-minX,maxY=-minX;
   for(float xx:new float[]{box.left(),box.right()})for(float yy:new float[]{box.top(),box.bottom()}){var p=project.apply(xx,yy);minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);minY=Math.min(minY,p.y);maxY=Math.max(maxY,p.y);}
   var bounds=new ScreenRectangle((int)Math.floor(minX),(int)Math.floor(minY),Math.max(1,(int)Math.ceil(maxX-minX)),Math.max(1,(int)Math.ceil(maxY-minY)));
   target.nextStratum();
   output.addGuiElement(new GuiElementRenderState(){
    public com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline(){return element.pipeline();}
    public TextureSetup textureSetup(){return element.textureSetup();}
    public ScreenRectangle scissorArea(){return null;}
    public ScreenRectangle bounds(){return bounds;}
    public void buildVertices(VertexConsumer c){element.buildVertices(new VertexConsumer(){
     public VertexConsumer addVertex(float xx,float yy,float zz){var p=project.apply(xx,yy);c.addVertex(p.x,p.y,zz);return this;}
     public VertexConsumer setColor(int r,int g,int b,int a){c.setColor(r,g,b,a);return this;}
     public VertexConsumer setColor(int color){c.setColor(color);return this;}
     public VertexConsumer setUv(float u,float v){c.setUv(u,v);return this;}
     public VertexConsumer setUv3(float u,float v){c.setUv3(u,v);return this;}
     public VertexConsumer setUv1(int u,int v){c.setUv1(u,v);return this;}
     public VertexConsumer setUv2(int u,int v){c.setUv2(u,v);return this;}
     public VertexConsumer setNormal(float xx,float yy,float zz){c.setNormal(xx,yy,zz);return this;}
     public VertexConsumer setLineWidth(float width){c.setLineWidth(width);return this;}
    });}
   });
  },net.minecraft.client.renderer.state.gui.GuiRenderState.TraverseRange.ALL);
 }
 private LaptopLid(){}
}
