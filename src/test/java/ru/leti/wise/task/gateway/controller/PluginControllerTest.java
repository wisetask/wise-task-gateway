package ru.leti.wise.task.gateway.controller;

import org.junit.jupiter.api.Test;
import ru.leti.graphql.types.GetAllPluginRequestInput;
import ru.leti.graphql.types.GraphType;
import ru.leti.graphql.types.ExecutePluginOnGraphsInput;
import ru.leti.graphql.types.Plugin;
import ru.leti.graphql.types.PluginInput;
import ru.leti.graphql.types.PluginType;
import ru.leti.wise.task.gateway.controller.support.AbstractControllerTest;
import ru.leti.wise.task.gateway.controller.support.TestData;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;

class PluginControllerTest extends AbstractControllerTest {

    private PluginController controller() {
        return controller(PluginController.class);
    }

    /**
     * Поле author в рантайме наполняет {@link ru.leti.wise.task.gateway.controller.PluginSchemaMapper}
     * (вызывается Spring GraphQL); в тесте повторяем это явно.
     */
    private void resolveAuthor(Plugin plugin) {
        plugin.setAuthor(controller(ru.leti.wise.task.gateway.controller.PluginSchemaMapper.class).getProfile(plugin));
    }

    @Test
    void getPlugin_mapsPluginWithAuthor() {
        pluginGrpcService.putPlugin(TestData.plugin("plugin-1", "author-1"));
        profileGrpcService.putProfile(TestData.profile("author-1", "author@example.com"));

        Plugin plugin = controller().getPlugin("plugin-1");
        resolveAuthor(plugin);

        assertThat(plugin.getId()).isEqualTo("plugin-1");
        assertThat(plugin.getName()).isEqualTo("plugin plugin-1");
        assertThat(plugin.getDescription()).isEqualTo("plugin description plugin-1");
        assertThat(plugin.getCategory()).isEqualTo("category");
        assertThat(plugin.getCreatedAt()).isEqualTo(OffsetDateTime.parse("2023-11-14T22:13:20.123Z"));
        assertThat(plugin.getUpdatedAt()).isEqualTo(OffsetDateTime.parse("2023-11-14T22:30:00.456Z"));
        assertThat(plugin.getGraphType()).isEqualTo(GraphType.DIRECT);
        assertThat(plugin.getPluginType()).isEqualTo(PluginType.GRAPH_PROPERTY);
        assertThat(plugin.getIsValid()).isTrue();
        assertThat(plugin.getIsInternal()).isTrue();
        assertThat(plugin.getBeanName()).isEqualTo("bean plugin-1");
        assertThat(plugin.getAuthor()).isNotNull();
        assertThat(plugin.getAuthor().getId()).isEqualTo("author-1");
    }

    @Test
    void getPlugin_whenProfileServiceFails_returnsNullAuthorWithoutNpe() {
        pluginGrpcService.putPlugin(TestData.plugin("plugin-1", "author-1"));
        profileGrpcService.failGetProfile();

        Plugin plugin = controller().getPlugin("plugin-1");
        resolveAuthor(plugin);

        assertThat(plugin.getId()).isEqualTo("plugin-1");
        assertThat(plugin.getAuthor()).isNull();
    }

    @Test
    void getAllPlugins_mapsItemsAndToleratesMissingAuthors() {
        pluginGrpcService.putPlugin(TestData.plugin("plugin-1", "author-1"));
        pluginGrpcService.putPlugin(TestData.plugin("plugin-2", "author-2"));
        profileGrpcService.putProfile(TestData.profile("author-1", "author1@example.com"));

        var response = controller().getAllPlugins(GetAllPluginRequestInput.newBuilder().build());
        response.getItems().forEach(this::resolveAuthor);

        assertThat(response.getItems()).hasSize(2);
        assertThat(response.getPagination().getTotalCount()).isEqualTo(1L);
        assertThat(response.getItems().get(0).getAuthor().getId()).isEqualTo("author-1");
        assertThat(response.getItems().get(1).getAuthor()).isNull();
    }

    @Test
    void createPlugin_mapsCreatedPluginWithCurrentUser() {
        profileGrpcService.putProfile(TestData.profile(CURRENT_USER_ID, "current@example.com"));

        var input = new PluginInput();
        input.setId("plugin-new");
        input.setName("new plugin");
        input.setDescription("new plugin description");
        input.setCategory("category");
        input.setJarFile("AQID");
        input.setAuthorId(CURRENT_USER_ID);
        input.setIsValid(true);
        input.setGraphType(GraphType.UNDIRECT);
        input.setPluginType(PluginType.GRAPH_PROPERTY);
        input.setIsInternal(false);

        Plugin created = controller().createPlugin(input);
        resolveAuthor(created);

        assertThat(created.getId()).isEqualTo("plugin-new");
        assertThat(created.getName()).isEqualTo("new plugin");
        assertThat(created.getGraphType()).isEqualTo(GraphType.UNDIRECT);
        assertThat(created.getPluginType()).isEqualTo(PluginType.GRAPH_PROPERTY);
        assertThat(created.getIsInternal()).isFalse();
        assertThat(pluginGrpcService.getPlugin("plugin-new").getFile()).isEqualTo("AQID");
        assertThat(created.getAuthor().getId()).isEqualTo(CURRENT_USER_ID);
    }

    @Test
    void checkPluginImplementation_mapsGraphTestResults() {
        graphGrpcService.putGraph(TestData.graph("graph-1", "author-1"));
        profileGrpcService.putProfile(TestData.profile("author-1", "author@example.com"));

        var result = controller().checkPluginImplementation("plugin-1", "file.jar");

        assertThat(result.getResult()).isTrue();
        assertThat(result.getGraphTestResults()).hasSize(1);
        var graphTestResult = result.getGraphTestResults().get(0);
        assertThat(graphTestResult.getResult()).isEqualTo("result");
        assertThat(graphTestResult.getOriginalResult()).isEqualTo("original result");
        assertThat(graphTestResult.getOriginalTimeResult()).isEqualTo(100);
        assertThat(graphTestResult.getTimeResult()).isEqualTo(50);
        assertThat(graphTestResult.getGraphs()).hasSize(1);
        assertThat(graphTestResult.getGraphs().get(0).getId()).isEqualTo("graph-1");
    }

    @Test
    void checkPluginImplementation_usesEmbeddedGraphsWithoutGraphService() {
        graphGrpcService.failGetGraphsByIds();

        var result = controller().checkPluginImplementation("plugin-1", "file.jar");

        assertThat(result.getResult()).isTrue();
        assertThat(result.getGraphTestResults()).hasSize(1);
        assertThat(result.getGraphTestResults().get(0).getGraphs()).hasSize(1);
    }

    @Test
    void executePluginOnGraphs_mapsGraphWithVertices() {
        var input = new ExecutePluginOnGraphsInput();
        input.setPluginId("plugin-1");
        input.setGraphs(java.util.List.of(TestData.graphInput("payload-graph")));

        assertThat(controller().executePluginOnGraphs(input)).containsExactly("true");

        var grpcRequest = pluginGrpcService.getLastExecuteRequest();
        assertThat(grpcRequest).isNotNull();
        assertThat(grpcRequest.getPluginId()).isEqualTo("plugin-1");
        assertThat(grpcRequest.getGraphsCount()).isEqualTo(1);
        assertThat(grpcRequest.getGraphs(0).getVertexListCount()).isEqualTo(1);
        assertThat(grpcRequest.getGraphs(0).getVertexList(0).getLabel()).isEqualTo("v");
        assertThat(grpcRequest.getGraphs(0).getVertexList(0).getXCoordinate()).isEqualTo(1);
        assertThat(grpcRequest.getGraphs(0).getVertexList(0).getYCoordinate()).isEqualTo(2);
    }

    @Test
    void validatePlugin_returnsValidatedId() {
        assertThat(controller().validatePlugin("plugin-1")).isEqualTo("plugin-1");
    }

    @Test
    void deletePlugin_returnsDeletedId() {
        pluginGrpcService.putPlugin(TestData.plugin("plugin-1", "author-1"));

        assertThat(controller().deletePlugin("plugin-1")).isEqualTo("plugin-1");
    }
}
