package org.cneko.justarod.api;

public interface VisualSized {

    /**
     * 该实体渲染时**最长的那条边**，单位是格（世界单位）。
     *
     * <p>必须包含渲染器自己做的缩放（等级、遗传学、幼年 0.5 倍…），但**不要**再乘
     * 实体自身的 {@code minecraft:scale} 属性——碰撞箱已经含了它，渲染管线也会再乘一次。
     */
    float visualSize();
}
