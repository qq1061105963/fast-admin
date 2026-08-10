package cc.oofo.ai.rag.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.BadSqlGrammarException;

import cc.oofo.ai.rag.entity.AiKnowledgeDocument;
import cc.oofo.ai.rag.mapper.AiKnowledgeDocumentMapper;

class RagFileReferenceCheckerTest {

    private final AiKnowledgeDocumentMapper mapper = mock(AiKnowledgeDocumentMapper.class);
    private final RagFileReferenceChecker checker = new RagFileReferenceChecker(mapper);

    @Test
    void ignoresOnlyMissingOptionalKnowledgeDocumentTable() {
        when(mapper.selectList(any())).thenThrow(new BadSqlGrammarException("check reference", "SELECT",
                new SQLException("Table does not exist", "42S02", 1146)));

        assertThat(checker.checkReference("file-1")).isEmpty();
    }

    @Test
    void propagatesOtherSqlGrammarErrors() {
        BadSqlGrammarException failure = new BadSqlGrammarException("check reference", "SELECT",
                new SQLException("Syntax error", "42000", 1064));
        when(mapper.selectList(any())).thenThrow(failure);

        assertThatThrownBy(() -> checker.checkReference("file-1")).isSameAs(failure);
    }

    @Test
    void protectsFileReferencedByKnowledgeDocument() {
        AiKnowledgeDocument document = new AiKnowledgeDocument();
        document.setFileName("加工知识.xlsx");
        when(mapper.selectList(any())).thenReturn(List.of(document));

        assertThat(checker.checkReference("file-1")).hasValueSatisfying(
                reason -> assertThat(reason).contains("加工知识.xlsx"));
    }
}
