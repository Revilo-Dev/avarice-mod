package com.revilodev.avarice.devtools;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.stream.Stream;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class KnowledgeCommandTest {
    @Test void knowledgeIdsAcceptNamespaces() throws Exception {
        assertEquals("avarice:salvage", IdentifierArgument.id().parse(new StringReader("avarice:salvage")).toString());
    }
    @Test void completionMatchesPathsWithOrWithoutTheNamespace() {
        for (var prefix : new String[]{"sal", "avarice:sal"}) {
            var result = SharedSuggestionProvider.suggestResource(Stream.of(Identifier.parse("avarice:salvage"), Identifier.parse("avarice:other")), new SuggestionsBuilder(prefix, 0)).join();
            assertEquals(java.util.List.of("avarice:salvage"), result.getList().stream().map(entry -> entry.getText()).toList());
        }
    }
}
