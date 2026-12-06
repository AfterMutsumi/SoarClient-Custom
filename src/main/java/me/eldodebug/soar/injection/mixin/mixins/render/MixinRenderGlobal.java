package me.eldodebug.soar.injection.mixin.mixins.render;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import me.eldodebug.soar.injection.interfaces.IMixinRenderGlobal;
import me.eldodebug.soar.injection.interfaces.IMixinVisGraph;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.util.EnumFacing;

@Mixin(RenderGlobal.class)
public class MixinRenderGlobal implements IMixinRenderGlobal {

    @Shadow
    private WorldClient theWorld;
    
    @ModifyVariable(method = "getVisibleFacings", at = @At("STORE"))
    private VisGraph limitScanVisGraph(VisGraph visgraph) {
        ((IMixinVisGraph) visgraph).setLimitScan(true);

        return visgraph;
    }
    
	@Override
	public WorldClient getWorldClient() {
		return theWorld;
	}
}
