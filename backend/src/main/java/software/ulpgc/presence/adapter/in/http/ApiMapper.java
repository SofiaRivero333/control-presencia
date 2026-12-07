package software.ulpgc.presence.adapter.in.http;

import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.contract.Api;
import software.ulpgc.presence.domain.*;

import java.util.List;

final class ApiMapper {
    private ApiMapper() {}

    static Api.Person person(Person person) {
        return new Api.Person(person.id(), person.name());
    }

    static Api.Schedule schedule(WorkSchedule schedule) {
        return new Api.Schedule(schedule.id(), schedule.name(), schedule.kind().name(),
                schedule.days().stream().sorted().map(Enum::name).toList(),
                schedule.parts().stream().map(part -> new Api.Part(part.start().toString(), part.end().toString())).toList(),
                schedule.post());
    }

    static Api.Assignment assignment(Assignment assignment) {
        return new Api.Assignment(assignment.id(), assignment.personId(), assignment.scheduleId(),
                assignment.from().toString(), assignment.until().toString());
    }

    static Api.Exception exception(CalendarException exception) {
        return new Api.Exception(exception.personId(), exception.date().toString(),
                exception.scheduleId(), exception.reason());
    }

    static Api.Punch punch(Punch punch) {
        return new Api.Punch(punch.id(), punch.personId(), punch.type().name(),
                punch.at().toString(), punch.workDate().toString(), punch.origin());
    }

    static Api.Current current(Views.Current current) {
        return new Api.Current(person(current.person()), current.workDate().toString(), current.now().toString(),
                current.present(), current.schedule(), ranges(current.expected()), punches(current.punches()));
    }

    static Api.Daily daily(Views.Daily daily) {
        var assessed = daily.assessment();
        return new Api.Daily(person(daily.person()), daily.date().toString(), daily.schedule(), ranges(daily.expected()),
                punches(daily.punches()), assessed.state().name(), assessed.expectedMinutes(), assessed.workedMinutes(),
                assessed.lateMinutes(), assessed.earlyMinutes(), assessed.deltaMinutes(), assessed.incidents());
    }

    static Api.Gap gap(Views.Gap gap) {
        return new Api.Gap(gap.post(), gap.range().start().toString(), gap.range().end().toString(),
                gap.range().duration().toMinutes());
    }

    static Api.Audit audit(Views.Audit event) {
        return new Api.Audit(event.id(), event.at().toString(), event.action(), event.subject(), event.detail());
    }

    private static List<Api.Range> ranges(List<TimeRange> ranges) {
        return ranges.stream().map(range -> new Api.Range(range.start().toString(), range.end().toString())).toList();
    }

    private static List<Api.Punch> punches(List<Punch> punches) {
        return punches.stream().map(ApiMapper::punch).toList();
    }
}