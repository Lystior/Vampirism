package de.teamlapen.vampirism;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;

public final class VampireCommand {
    private VampireCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("vampirism")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("make")
                        .executes(c -> setVampire(c, List.of(c.getSource().getPlayerOrException()), true))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(c -> setVampire(c, EntityArgument.getPlayers(c, "targets"), true))))
                .then(Commands.literal("cure")
                        .executes(c -> setVampire(c, List.of(c.getSource().getPlayerOrException()), false))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(c -> setVampire(c, EntityArgument.getPlayers(c, "targets"), false))))
                .then(Commands.literal("blood")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(0, VampireData.MAX_BLOOD))
                                        .executes(VampireCommand::setBlood)))));
    }

    private static int setVampire(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> players, boolean vampire) {
        for (ServerPlayer player : players) {
            boolean was = player.getData(ModRegistry.VAMPIRE).vampire;
            VampireEvents.setVampire(player, vampire);
            if (was != vampire) {
                player.sendSystemMessage(Component.translatable(vampire ? "message.vampirism.became_vampire" : "message.vampirism.cured"));
            }
        }
        int count = players.size();
        context.getSource().sendSuccess(() -> Component.translatable(vampire ? "commands.vampirism.make" : "commands.vampirism.cure", count), true);
        return count;
    }

    private static int setBlood(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "targets");
        int amount = IntegerArgumentType.getInteger(context, "amount");
        for (ServerPlayer player : players) {
            VampireData data = player.getData(ModRegistry.VAMPIRE);
            data.blood = amount;
            data.dirty = true;
        }
        context.getSource().sendSuccess(() -> Component.translatable("commands.vampirism.blood", players.size(), amount), true);
        return players.size();
    }
}
