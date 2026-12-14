package com.mxlfall.forja;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

public final class PcGameValidatorTest {
    static void put(Path root,String name,String text)throws IOException{
        Path file=root.resolve(name);
        Files.createDirectories(file.getParent());
        Files.write(file,text.getBytes(StandardCharsets.UTF_8));
    }
    static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
    public static void main(String[] args)throws Exception{
        Path tmp=Files.createTempDirectory("forja-validation-");
        Path empty=Files.createDirectory(tmp.resolve("empty"));
        check(!PcGameValidator.valid(empty.toFile(),"Visual Novel"),"empty folder accepted as VN");
        check(!PcGameValidator.valid(empty.toFile(),"RPG Maker"),"empty folder accepted as RPG");
        put(empty,"random.rpy","# unrelated");
        put(empty,"Game.ini","[Game]");
        check(!PcGameValidator.valid(empty.toFile(),"Visual Novel"),"single script accepted");
        check(!PcGameValidator.valid(empty.toFile(),"RPG Maker"),"single ini accepted");
        Path vn=Files.createDirectory(tmp.resolve("vn"));
        put(vn,"game/script.rpy","label start:\n    return\n");
        put(vn,"game/options.rpy","define config.name = \"Test\"");
        put(vn,"game/screens.rpy","screen test():\n    pass");
        check(PcGameValidator.valid(vn.toFile(),"Visual Novel"),"standard VN rejected");
        check(!PcGameValidator.valid(vn.toFile(),"RPG Maker"),"VN accepted as RPG");
        check(PcGameValidator.renpy(vn.toFile()).equals(vn.resolve("game").toFile()),"wrong content directory");
        Path compiled=Files.createDirectory(tmp.resolve("compiled"));
        for(String name:new String[]{"script","options","screens"})put(compiled,name+".rpyc","RENPY RPC2 synthetic header");
        check(PcGameValidator.valid(compiled.toFile(),"Visual Novel"),"compiled layout rejected");
        Path archive=Files.createDirectory(tmp.resolve("archive"));
        put(archive,"game/archive.rpa","RPA-3.0 0000000000000040 00000001\n");
        check(!PcGameValidator.valid(archive.toFile(),"Visual Novel"),"unaccompanied archive accepted");
        put(archive,"renpy/__init__.py","# runtime");
        put(archive,"Example.sh","#!/bin/sh");
        check(PcGameValidator.valid(archive.toFile(),"Visual Novel"),"packaged VN rejected");
        Path classic=Files.createDirectory(tmp.resolve("classic"));
        put(classic,"Game.ini","[Game]");
        put(classic,"Data/System.rvdata2","data");
        put(classic,"Data/Actors.rvdata2","data");
        put(classic,"Data/MapInfos.rvdata2","data");
        check("RPG Maker VX Ace".equals(PcGameValidator.rpg(classic.toFile())),"VX Ace not recognized");
        Path mv=Files.createDirectory(tmp.resolve("mv"));
        put(mv,"www/index.html","<html></html>");
        put(mv,"www/js/rpg_core.js","// core");
        put(mv,"www/data/System.json","{}");
        check("RPG Maker MV".equals(PcGameValidator.rpg(mv.toFile())),"MV not recognized");
        Files.delete(mv.resolve("www/data/System.json"));
        check(!PcGameValidator.valid(mv.toFile(),"RPG Maker"),"incomplete MV accepted");
        System.out.println("All PC folder structure tests passed.");
    }
}
