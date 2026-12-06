package ru.leti.wise.task.gateway.mapper;

import org.mapstruct.*;
import com.google.protobuf.Timestamp;
import ru.leti.graphql.types.*;
import ru.leti.wise.task.plugin.PluginGrpc;
import ru.leti.wise.task.plugin.PluginGrpc.PluginFilter;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.profile.ProfileOuterClass;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED,
        uses = {GraphMapper.class, ProfileMapper.class})
public interface PluginMapper {

    PluginFilter toPluginFilter(PluginFilterInput filter);

    PluginGrpc.GetAllPluginRequest toGetAllRequest(GetAllPluginRequestInput request);

    @Mapping(target = "id", source = "plugin.id")
    @Mapping(target = "createdAt", source = "plugin.createdAt", qualifiedByName = "pluginTimestampToString")
    @Mapping(target = "updatedAt", source = "plugin.updatedAt", qualifiedByName = "pluginTimestampToString")
    @Mapping(target = "author", ignore = true)
    Plugin toPlugin(PluginOuterClass.Plugin plugin);

    @Mapping(target = "authorId", expression = "java(authorId)")
    @Mapping(target = "file", source = "plugin.jarFile")
    PluginOuterClass.Plugin toPlugin(PluginInput plugin, @Context String authorId);

    @Mapping(target = "graphTestResults", source = "graphTestResultsList")
    ImplementationResult toImplementationResult(PluginOuterClass.ImplementationResult implementationResult);

    @Mapping(target = "graphs", source = "graphsList")
    GraphTestResult toGraphTestResult(PluginOuterClass.GraphTestResult graphTestResult);

    @Mapping(target = "graphsList", source = "graphs", qualifiedByName = "graphWithoutAuthor")
    PluginGrpc.ExecutePluginOnGraphsRequest toExecuteRequest(ExecutePluginOnGraphsInput request);


    default PluginOuterClass.PluginType toPluginType(PluginType pluginType) {
        return PluginOuterClass.PluginType.valueOf(pluginType.name());
    }

    default PluginType toPluginType(PluginOuterClass.PluginType pluginType) {
        return PluginType.valueOf(pluginType.name());
    }

    default PluginOuterClass.GraphType toPluginType(GraphType graphType) {
        return PluginOuterClass.GraphType.valueOf(graphType.name());
    }

    default GraphType toPluginType(PluginOuterClass.GraphType graphType) {
        return GraphType.valueOf(graphType.name());
    }

    @Named("pluginTimestampToString")
    default OffsetDateTime toCreatedAt(Timestamp timestamp) {
        return timestamp == null ? null : java.time.Instant.ofEpochSecond(timestamp.getSeconds(), timestamp.getNanos()).atOffset(ZoneOffset.UTC);
    }
}
