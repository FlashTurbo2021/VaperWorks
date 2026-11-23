package com.createfly.vaporworks.clientonly;
final class ModelTestQuads {
 static java.util.List<net.minecraft.client.resources.model.geometry.BakedQuad> all(net.minecraft.client.renderer.item.ItemStackRenderState.LayerRenderState layer) throws ReflectiveOperationException {
  var field=layer.getClass().getDeclaredField("quads");field.setAccessible(true);
  return ((net.minecraft.client.resources.model.geometry.ItemQuads)field.get(layer)).all();
 }
}
