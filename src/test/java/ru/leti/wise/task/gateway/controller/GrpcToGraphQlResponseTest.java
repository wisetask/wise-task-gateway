package ru.leti.wise.task.gateway.controller;

import graphql.ExecutionInput;
import graphql.scalars.ExtendedScalars;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.graphql.data.method.annotation.support.AnnotatedControllerConfigurer;
import org.springframework.graphql.execution.GraphQlSource;
import ru.leti.wise.task.gateway.controller.support.AbstractControllerTest;
import ru.leti.wise.task.gateway.controller.support.TestData;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GrpcToGraphQlResponseTest extends AbstractControllerTest {

    private GraphQlSource source;

    @BeforeEach
    void setUpGraphQl() {
        var controllers = new AnnotatedControllerConfigurer();
        controllers.setApplicationContext(context);
        controllers.afterPropertiesSet();
        source = GraphQlSource.schemaResourceBuilder()
                .schemaResources(
                        new ClassPathResource("graphql/schema.graphqls"),
                        new ClassPathResource("graphql/common.graphqls"),
                        new ClassPathResource("graphql/profile.graphqls"),
                        new ClassPathResource("graphql/plugin.graphqls"),
                        new ClassPathResource("graphql/task.graphqls"),
                        new ClassPathResource("graphql/graph.graphqls"),
                        new ClassPathResource("graphql/statistic.graphqls"))
                .configureRuntimeWiring(controllers)
                .configureRuntimeWiring(builder -> builder
                        .scalar(ExtendedScalars.GraphQLLong)
                        .scalar(ExtendedScalars.DateTime))
                .defaultTypeResolver(environment -> environment.getSchema()
                        .getObjectType(environment.getObject().getClass().getSimpleName()))
                .build();
    }

    @Test
    void pluginGrpcResponseAppearsInGraphQl() {
        pluginGrpcService.putPlugin(TestData.plugin("plugin-1", "author-1"));
        profileGrpcService.putProfile(TestData.profile("author-1", "author@example.com"));

        var data = execute("""
                { getPlugin(id: "plugin-1") {
                    id name description category graphType pluginType isValid isInternal
                    author { id email }
                } }
                """);

        assertThat(data).containsKey("getPlugin");
        assertThat(asMap(data.get("getPlugin"))).containsEntry("id", "plugin-1")
                .containsEntry("graphType", "DIRECT")
                .containsEntry("pluginType", "GRAPH_PROPERTY")
                .containsEntry("isValid", true)
                .containsEntry("isInternal", true);
        assertThat(asMap(asMap(data.get("getPlugin")).get("author")))
                .containsEntry("email", "author@example.com");
    }

    @Test
    void taskGrpcResponseAndGraphTimestampAppearInGraphQl() {
        taskGrpcService.putTask(TestData.taskGraph("task-1", "author-1", List.of("plugin-1")));
        pluginGrpcService.putPlugin(TestData.plugin("plugin-1", "author-1"));
        profileGrpcService.putProfile(TestData.profile("author-1", "author@example.com"));

        var data = execute("""
                { getTask(id: "task-1") {
                    __typename id name taskType isPublic author { id }
                    ... on TaskGraph {
                        graphType isHiddenMistake createdAt updatedAt
                        conditions { value plugin { id name } }
                        graph { id createdAt vertexList { id xCoordinate yCoordinate } }
                    }
                } }
                """);

        var task = asMap(data.get("getTask"));
        assertThat(task).containsEntry("__typename", "TaskGraph")
                .containsEntry("id", "task-1")
                .containsEntry("graphType", "UNDIRECT")
                .containsEntry("createdAt", "2023-11-14T22:13:20.123Z")
                .containsEntry("updatedAt", "2023-11-14T22:30:00.456Z")
                .containsEntry("taskType", "GRAPH");
        assertThat(asMap(task.get("author"))).containsEntry("id", "author-1");
        assertThat(asMap(((List<?>) task.get("conditions")).getFirst())).containsEntry("value", "true");
        var graph = asMap(task.get("graph"));
        assertThat(graph).containsEntry("id", "graph-task-1")
                .containsEntry("createdAt", "2023-11-14T22:13:20.123Z");
        assertThat(asMap(((List<?>) graph.get("vertexList")).getFirst()))
                .containsEntry("xCoordinate", 10).containsEntry("yCoordinate", 20);
    }

    @Test
    void implementationCheckMapsEmbeddedGrpcGraphs() {
        var data = execute("""
                mutation { checkPluginImplementation(id: "plugin-1", file: "AQID") {
                    result graphTestResults {
                        originalTimeResult timeResult result originalResult
                        graphs { id createdAt }
                    }
                } }
                """);

        var response = asMap(data.get("checkPluginImplementation"));
        assertThat(response).containsEntry("result", true);
        var testResult = asMap(((List<?>) response.get("graphTestResults")).getFirst());
        assertThat(testResult).containsEntry("originalTimeResult", 100)
                .containsEntry("timeResult", 50);
        assertThat(asMap(((List<?>) testResult.get("graphs")).getFirst()))
                .containsEntry("id", "graph-1")
                .containsEntry("createdAt", "2023-11-14T22:13:20.123Z");
    }

    @Test
    void executePluginMutationMapsOneGraphAndReturnsGrpcResults() {
        var data = execute("""
                mutation {
                    executePluginOnGraphs(executePluginRequest: {
                        pluginId: "plugin-1"
                        graphs: [{
                            id: "graph-1", vertexCount: 1, edgeCount: 0,
                            isDirect: true, isNamed: false,
                            vertexList: [{id: 1, xCoordinate: 10, yCoordinate: 20, color: RED}],
                            edgeList: []
                        }]
                    })
                }
                """);

        assertThat(data.get("executePluginOnGraphs")).isEqualTo(List.of("true"));
        var request = pluginGrpcService.getLastExecuteRequest();
        assertThat(request.getPluginId()).isEqualTo("plugin-1");
        assertThat(request.getGraphsCount()).isEqualTo(1);
        assertThat(request.getGraphs(0).getVertexList(0).getXCoordinate()).isEqualTo(10);
    }

    @Test
    void solutionGraphMapsGrpcGraphList() {
        taskGrpcService.putSolution(TestData.solutionGraph("solution-1", "task-1", "author-1", List.of()));

        var data = execute("""
                { getTaskSolution(id: "solution-1") {
                    __typename id isCorrect
                    ... on SolutionGraph { graphs { id createdAt } }
                } }
                """);

        var solution = asMap(data.get("getTaskSolution"));
        assertThat(solution).containsEntry("__typename", "SolutionGraph")
                .containsEntry("isCorrect", true);
        assertThat(asMap(((List<?>) solution.get("graphs")).getFirst()))
                .containsEntry("id", "solution-graph-solution-1");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> execute(String query) {
        var result = source.graphQl().execute(ExecutionInput.newExecutionInput().query(query).build());
        assertThat(result.getErrors()).isEmpty();
        return result.getData();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        return (Map<String, Object>) value;
    }
}
