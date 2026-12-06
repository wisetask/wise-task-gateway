package ru.leti.wise.task.gateway.mapper;

import org.mapstruct.*;
import com.google.protobuf.Timestamp;
import org.springframework.stereotype.Component;
import ru.leti.graphql.types.*;
import ru.leti.wise.task.profile.ProfileOuterClass;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.TaskGrpc.GetAllTaskRequest;
import ru.leti.wise.task.task.TaskGrpc.TaskFilter;
import ru.leti.wise.task.task.TaskOuterClass;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;


@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED,
        uses = {GraphMapper.class, PluginMapper.class, ProfileMapper.class})
public interface TaskMapper {

    TaskFilter toTaskFilter(TaskFilterInput filter);
    GetAllTaskRequest toGetAllRequest(GetAllTaskRequestInput request);

    @Mapping(target = "conditionList", source = "condition")
    @Mapping(target = "graph", source = "graph", qualifiedByName = "graphWithAuthor")
    TaskOuterClass.TaskGraph toGrpcTaskGraph(TaskGraphInput taskGraph, @Context String authorId);

    @Named("toTask")
    default Task toTask(TaskOuterClass.Task task) {
        if (task.hasTaskGraph()) {
            return toTaskGraph(task);
        } else {
            return toTaskImplementation(task);
        }
    }


    @Mapping(target = "taskImplementation", ignore = true)
    @Mapping(target = "taskGraph", source = ".")
    @Mapping(target = "authorId", expression = "java(authorId)")
    TaskOuterClass.Task toTaskGraph(TaskGraphInput taskGraph, @Context String authorId);


    @Mapping(target = "taskGraph", ignore = true)
    @Mapping(target = "taskImplementation", source = ".")
    @Mapping(target = "authorId", expression = "java(authorId)")
    TaskOuterClass.Task toTaskImplementation(TaskImplementationInput taskImplementation, @Context String authorId);

    @Mapping(target = ".", source = "task.taskGraph")
    @Mapping(target = "id", source = "task.id")
    @Mapping(target = "createdAt", source = "task.createdAt", qualifiedByName = "taskTimestampToString")
    @Mapping(target = "updatedAt", source = "task.updatedAt", qualifiedByName = "taskTimestampToString")
    @Mapping(target = "author", ignore = true)
    TaskGraph toTaskGraph(TaskOuterClass.Task task);

    @Mapping(target = ".", source = "task.taskImplementation")
    @Mapping(target = "id", source = "task.id")
    @Mapping(target = "createdAt", source = "task.createdAt", qualifiedByName = "taskTimestampToString")
    @Mapping(target = "updatedAt", source = "task.updatedAt", qualifiedByName = "taskTimestampToString")
    @Mapping(target = "author", ignore = true)
    TaskImplementation toTaskImplementation(TaskOuterClass.Task task);

    @Mapping(target = "plugin", ignore = true)
    PluginInfo toPluginInfo(TaskOuterClass.PluginInfo pluginInfo);

    default TaskOuterClass.TaskType toTaskType(TaskType taskType) {
        return TaskOuterClass.TaskType.valueOf(taskType.name());
    }

    default TaskOuterClass.PluginType toPluginType(PluginType pluginType) {
        return TaskOuterClass.PluginType.valueOf(pluginType.name());
    }

    default PluginType toPluginType(TaskOuterClass.PluginType pluginType) {
        return PluginType.valueOf(pluginType.name());
    }

    @Named("taskTimestampToString")
    default OffsetDateTime toCreatedAt(Timestamp timestamp) {
        return timestamp == null ? null : java.time.Instant.ofEpochSecond(timestamp.getSeconds(), timestamp.getNanos()).atOffset(ZoneOffset.UTC);
    }
}
