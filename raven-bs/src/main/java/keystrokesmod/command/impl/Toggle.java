package keystrokesmod.command.impl;

import keystrokesmod.Raven;
import keystrokesmod.command.Command;
import keystrokesmod.command.CommandInput;
import keystrokesmod.module.CommandRangeProvider;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.Utils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Toggle extends Command {
    public Toggle() {
        super("toggle", "t");
    }

    @Override
    public boolean isAlwaysAvailable() {
        return true;
    }

    @Override
    public void execute(CommandInput input) {
        if (input.argumentCount() == 0) {
            showUsage();
            return;
        }

        ModuleMatch match = findModule(input);
        if (match == null) {
            replyWithHeader("&cModule not found.");
            return;
        }

        Module module = match.module;
        if (match.valueCount != 0 && match.valueCount != 2) {
            showUsage();
            return;
        }

        Double minimum = null;
        Double maximum = null;
        if (match.valueCount == 2) {
            int firstValue = input.argumentCount() - 2;
            minimum = parseNumber(input.getArgument(firstValue));
            maximum = parseNumber(input.getArgument(firstValue + 1));
            if (minimum == null || maximum == null) {
                replyWithHeader("&7Minimum and maximum must be numbers. Example: &b"
                        + prefixed("toggle") + " Reach 3.0 3.2&7.");
                return;
            }
        }

        if (!module.canBeEnabled()) {
            replyWithHeader("&7" + module.getName() + " &7cannot be toggled.");
            return;
        }

        SliderSetting[] range = match.valueCount == 2 ? getCommandRange(module) : null;
        if (match.valueCount == 2 && !isUsableRange(range)) {
            replyWithHeader("&7" + module.getName() + " &7does not support minimum/maximum values.");
            return;
        }

        if (range != null) {
            // The sliders clamp and round themselves, so read the values back for
            // the reply instead of echoing the raw command input.
            range[0].setValueWithEvent(Math.min(minimum, maximum));
            range[1].setValueWithEvent(Math.max(minimum, maximum));
        }

        module.toggle();

        StringBuilder message = new StringBuilder("&7")
                .append(module.getName())
                .append(' ')
                .append(module.isEnabled() ? "&aenabled" : "&cdisabled")
                .append("&7.");
        if (range != null) {
            message.append(" &7Range: &b")
                    .append(Utils.asWholeNum(range[0].getInput()))
                    .append('-')
                    .append(Utils.asWholeNum(range[1].getInput()))
                    .append("&7.");
        }
        replyWithHeader(message.toString());

        if (module == ModuleManager.reach && module.isEnabled()
                && ModuleManager.reachChance != null && ModuleManager.reachChance.isEnabled()) {
            replyWithHeader("&7Note: &bChance of above lowest reach &7is enabled and currently controls reach.");
        }

        if (range != null && ModuleManager.hud != null && ModuleManager.hud.isEnabled()
                && !ModuleManager.organizedModules.isEmpty()) {
            ModuleManager.sort();
        }
    }

    @Override
    public List<String> suggest(CommandInput input) {
        Set<String> completions = new LinkedHashSet<>();
        String query = input.argumentCount() == 0 ? "" : normalize(input.joinArguments(0));

        addModuleSuggestions(completions, ModuleManager.modules, query);
        addModuleSuggestions(completions, getScriptModules(), query);
        return new ArrayList<>(completions);
    }

    @Override
    public int getSuggestionArgumentStart(CommandInput input) {
        return 0;
    }

    /**
     * Matches the longest leading run of arguments that resolves to a module.
     * This keeps module names that contain spaces or numbers working while
     * leaving any trailing arguments available for range values.
     */
    private ModuleMatch findModule(CommandInput input) {
        String[] arguments = input.getArguments();
        for (int length = arguments.length; length >= 1; length--) {
            Module module = findModule(joinArguments(arguments, length));
            if (module != null) {
                return new ModuleMatch(module, arguments.length - length);
            }
        }
        return null;
    }

    private Module findModule(String query) {
        Module module = ModuleManager.getModule(query);
        if (module != null) {
            return module;
        }

        String normalizedQuery = normalize(query);
        if (normalizedQuery.isEmpty()) {
            return null;
        }
        for (Module scriptModule : getScriptModules()) {
            if (normalize(scriptModule.getName()).equals(normalizedQuery)) {
                return scriptModule;
            }
        }
        return null;
    }

    private String joinArguments(String[] arguments, int endExclusive) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < endExclusive; i++) {
            if (i > 0) {
                builder.append(' ');
            }
            builder.append(arguments[i]);
        }
        return builder.toString();
    }

    private Double parseNumber(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            double parsed = Double.parseDouble(value);
            if (Double.isNaN(parsed) || Double.isInfinite(parsed)) {
                return null;
            }
            return parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private SliderSetting[] getCommandRange(Module module) {
        if (!(module instanceof CommandRangeProvider)) {
            return null;
        }
        return ((CommandRangeProvider) module).getCommandRange();
    }

    private boolean isUsableRange(SliderSetting[] range) {
        return range != null && range.length >= 2 && range[0] != null && range[1] != null;
    }

    private List<Module> getScriptModules() {
        if (Raven.scriptManager == null || Raven.scriptManager.scripts == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Raven.scriptManager.scripts.values());
    }

    private void addModuleSuggestions(Set<String> completions, Iterable<Module> modules, String query) {
        for (Module module : modules) {
            if (normalize(module.getName()).startsWith(query)) {
                completions.add(module.getName());
            }
        }
    }

    private String normalize(String value) {
        return ModuleManager.normalizeModuleName(value);
    }

    private void showUsage() {
        replyWithHeader("&7Usage: &b" + prefixed("toggle") + " <module> [min] [max]&7. "
                + "Provide both values or neither.");
    }

    private static final class ModuleMatch {
        private final Module module;
        private final int valueCount;

        private ModuleMatch(Module module, int valueCount) {
            this.module = module;
            this.valueCount = valueCount;
        }
    }
}
