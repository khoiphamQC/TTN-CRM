package com.ttncrm.activities.web;

import com.ttncrm.activities.application.ActivityService;
import com.ttncrm.activities.application.CalendarAndEmailService;
import com.ttncrm.activities.web.ActivityDtos.ActivityResponse;
import com.ttncrm.activities.web.ActivityDtos.CreateActivityRequest;
import com.ttncrm.activities.web.ActivityDtos.ScheduleMeetingRequest;
import com.ttncrm.activities.web.ActivityDtos.SendCrmEmailRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/activities")
public class ActivityController {

    private final ActivityService activityService;
    private final CalendarAndEmailService calendarAndEmailService;

    public ActivityController(
            ActivityService activityService,
            CalendarAndEmailService calendarAndEmailService
    ) {
        this.activityService = activityService;
        this.calendarAndEmailService = calendarAndEmailService;
    }

    @GetMapping
    public List<ActivityResponse> list(
            @RequestParam String entityType,
            @RequestParam UUID entityId
    ) {
        return activityService.listActivities(entityType, entityId);
    }

    @PostMapping
    public ResponseEntity<ActivityResponse> create(@Valid @RequestBody CreateActivityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(activityService.createActivity(request));
    }

    @PostMapping("/send-email")
    public ResponseEntity<ActivityResponse> sendEmail(@Valid @RequestBody SendCrmEmailRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(calendarAndEmailService.sendCrmEmail(request));
    }

    @PostMapping("/meetings")
    public ResponseEntity<ActivityResponse> scheduleMeeting(@Valid @RequestBody ScheduleMeetingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(calendarAndEmailService.scheduleMeeting(request));
    }

    @GetMapping("/{activityId}/calendar.ics")
    public ResponseEntity<byte[]> exportIcs(@PathVariable UUID activityId) {
        String ics = calendarAndEmailService.exportActivityIcs(activityId);
        String shortId = activityId.toString().substring(0, 8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"meeting-" + shortId + ".ics\"")
                .body(ics.getBytes(StandardCharsets.UTF_8));
    }
}
