package dev.southside.command.argument;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.southside.Southside;
import dev.southside.module.Module;
import dev.southside.module.ModuleManager;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public class ModuleArgumentType implements ArgumentType<Module> {
    public static final ModuleArgumentType INSTANCE = new ModuleArgumentType();
    private static final DynamicCommandExceptionType UNKNOWN_MODULE =
            new DynamicCommandExceptionType(ModuleArgumentType::createUnknownModuleMessage);
    private static final Collection<String> EXAMPLES = Southside.INSTANCE.getModuleManager().getConfigModules()
            .stream()
            .limit(3)
            .map(Module::getNameId)
            .collect(Collectors.toList());

    private ModuleArgumentType() {
    }

    public static ModuleArgumentType getInstance() {
        return INSTANCE;
    }

    public static Module getModule(CommandContext<?> context) {
        return context.getArgument("module", Module.class);
    }

    @Override
    public Module parse(StringReader reader) throws CommandSyntaxException {
        String input = reader.readString();
        String moduleName = input.replaceAll("-", " ");
        return Southside.INSTANCE.getModuleManager().modules.stream()
                .filter(module -> ModuleManager.matchesName(moduleName, module))
                .findFirst()
                .orElseThrow(() -> UNKNOWN_MODULE.create(input));
    }

    private static Message createUnknownModuleMessage(Object name) {
        return Component.literal("Module with name " + name + " doesn't exist.");
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
                Southside.INSTANCE.getModuleManager().getConfigModules().stream().map(Module::getNameId), builder);
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}
