package ru.leti.wise.task.gateway.mapper;

import com.google.protobuf.ByteString;
import org.mapstruct.*;
import ru.leti.graphql.types.*;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.TaskOuterClass;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED,
        uses = {GraphMapper.class, PluginMapper.class})
public interface SolutionMapper {

    TaskGrpc.GetAllTaskSolutionsRequest toGetAllRequest(GetAllTaskSolutionsRequestInput request);

    default Solution toSolution(TaskOuterClass.Solution solution) {
        if (solution.hasSolutionGraph()) {
            return toSolutionGraph(solution);
        } else if (solution.hasSolutionImplementation()) {
            return toSolutionImplementation(solution);
        }
        throw new IllegalArgumentException("Решение должно содержать граф или реализацию");
    }

    @Mapping(target = "solutionImplementation", ignore = true)
    @Mapping(target = "id", expression = "java(java.util.UUID.randomUUID().toString())")
    @Mapping(target = "authorId", expression = "java(authorId)")
    @Mapping(target = "solutionGraph.graphsList", source = "solution.graphs", qualifiedByName = "graphWithoutAuthor")
    @Mapping(target = "isCorrect", ignore = true)
    TaskOuterClass.Solution toSolutionGraph(SolutionGraphInput solution, @Context String authorId);

    @Mapping(target = "solutionGraph", ignore = true)
    @Mapping(target = "id", expression = "java(solutionId(solution.getId()))")
    @Mapping(target = "solutionImplementation.file", source = "solution.file")
    @Mapping(target = "authorId", expression = "java(authorId)")
    @Mapping(target = "isCorrect", ignore = true)
    TaskOuterClass.Solution toSolutionImplementation(SolutionImplementationInput solution, @Context String authorId);

    @Mapping(target = ".", source = "solution.solutionGraph")
    @Mapping(target = "graphs", source = "solution.solutionGraph.graphsList")
    SolutionGraph toSolutionGraph(TaskOuterClass.Solution solution);

    @Mapping(target = ".", source = "solution.solutionImplementation")
    @Mapping(target = "implementationResult", source = "solution.solutionImplementation.implementationResultList")
    SolutionImplementation toSolutionImplementation(TaskOuterClass.Solution solution);

    @Mapping(target = "plugin", ignore = true)
    PluginResult toPluginResult(TaskOuterClass.PluginResult pluginResult);

    default ByteString toFile(String base64) {
        return ByteString.copyFrom(java.util.Base64.getDecoder().decode(base64));
    }

    default String solutionId(String id) {
        return id == null || id.isBlank() ? java.util.UUID.randomUUID().toString() : id;
    }

}
