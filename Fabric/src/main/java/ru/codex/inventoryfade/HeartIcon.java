package ru.codex.inventoryfade;

import net.minecraft.resources.Identifier;

enum HeartIcon {
    CONTAINER("container"), NORMAL(""), POISIONED("poisoned_"),
    WITHERED("withered_"), ABSORBING("absorbing_"), FROZEN("frozen_");
    private final Identifier[] icons=new Identifier[8];
    HeartIcon(String prefix){
        for(int i=0;i<8;i++){
            String path=prefix;
            if(prefix.equals("container"))path+=(i&4)!=0?"_hardcore":"";
            else path+=((i&4)!=0?"hardcore_":"")+((i&2)!=0?"half":"full");
            icons[i]=Identifier.withDefaultNamespace("hud/heart/"+path+((i&1)!=0?"_blinking":""));
        }
    }
    Identifier getSprite(boolean hardcore,boolean half,boolean blinking){
        return icons[(hardcore?4:0)|(half?2:0)|(blinking?1:0)];
    }
}
