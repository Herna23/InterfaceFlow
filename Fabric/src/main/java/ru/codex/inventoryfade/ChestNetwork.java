package ru.codex.inventoryfade;

import java.util.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.*;




public final class ChestNetwork implements net.fabricmc.api.ModInitializer {
    record Ask(BlockPos pos,int token) implements CustomPacketPayload {
        static final Type<Ask> TYPE=new Type<>(Identifier.fromNamespaceAndPath("inventoryfade","peek"));
        static final StreamCodec<RegistryFriendlyByteBuf,Ask> CODEC=StreamCodec.composite(
            BlockPos.STREAM_CODEC,Ask::pos,ByteBufCodecs.VAR_INT,Ask::token,Ask::new);
        public Type<Ask> type(){return TYPE;}
    }
    record Answer(int token,List<ItemStack> items) implements CustomPacketPayload {
        static final Type<Answer> TYPE=new Type<>(Identifier.fromNamespaceAndPath("inventoryfade","contents"));
        static final StreamCodec<RegistryFriendlyByteBuf,Answer> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Answer::token,ItemStack.OPTIONAL_LIST_STREAM_CODEC,Answer::items,Answer::new);
        public Type<Answer> type(){return TYPE;}
    }
    private static final Map<ServerPlayer,Integer> last=new WeakHashMap<>();
    public void onInitialize(){
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay().register(Ask.TYPE,Ask.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay().register(Answer.TYPE,Answer.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(Ask.TYPE,(request,ctx)->{
            var player=ctx.player();
            Integer prior=last.get(player);
            if(prior!=null&&player.tickCount-prior<6)return;
            last.put(player,player.tickCount);
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,new Answer(request.token(),snapshot(player,request.pos())));
        });
    }
    private static boolean permitted(ServerPlayer player){
        if(player.level().getServer().isSingleplayerOwner(player.nameAndId()))return true;
        return Files.isRegularFile(Path.of("config","interfaceflow","preview-access",player.getUUID()+".allow"));
    }
    static List<ItemStack> snapshot(ServerPlayer player,BlockPos pos){
        var level=player.level();
        if(!player.isAlive()||player.isSpectator()||!level.hasChunkAt(pos)
            ||!player.isWithinBlockInteractionRange(pos,0)||!permitted(player)
            ||!(player.pick(player.blockInteractionRange(),1,false) instanceof BlockHitResult hit)
            ||hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(pos))return List.of();
        var state=level.getBlockState(pos);
        if(!(level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity be)
            ||be.getLootTable()!=null||!be.canOpen(player))return List.of();
        Container contents=be;
        if(state.getBlock() instanceof ChestBlock chest){
            if(state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE){
                var other=pos.relative(ChestBlock.getConnectedDirection(state));
                if(!level.hasChunkAt(other)||!(level.getBlockEntity(other) instanceof ChestBlockEntity second)
                    ||second.getLootTable()!=null||!second.canOpen(player))return List.of();
            }
            contents=ChestBlock.getContainer(chest,state,level,pos,false);
        }else if(be instanceof ShulkerBoxBlockEntity box){
            if(box.getAnimationStatus()==ShulkerBoxBlockEntity.AnimationStatus.CLOSED &&
                !level.noCollision(net.minecraft.world.entity.monster.Shulker.getProgressDeltaAabb(1f,
                    state.getValue(ShulkerBoxBlock.FACING),0f,.5f,Vec3.atBottomCenterOf(pos)).deflate(1e-6)))return List.of();
        }else if(!(be instanceof BarrelBlockEntity))return List.of();
        if(contents==null||!contents.stillValid(player))return List.of();
        int size=contents.getContainerSize();
        if(size!=27&&size!=54)return List.of();
        List<ItemStack> result=new ArrayList<>(size);
        for(int i=0;i<size;i++)result.add(contents.getItem(i).copy());
        return result;
    }
}

