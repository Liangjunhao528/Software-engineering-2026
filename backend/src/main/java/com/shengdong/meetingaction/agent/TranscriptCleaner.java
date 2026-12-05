package com.shengdong.meetingaction.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.shengdong.meetingaction.entity.TranscriptSegment;
import org.springframework.stereotype.Component;

@Component
public class TranscriptCleaner {
    private static final Pattern SPEAKER_LINE =
            Pattern.compile("^\\s*([^\\s:：]{1,20})\\s*[:：]\\s*(.+)$");

    public List<TranscriptSegment> clean(Long meetingId, String rawText) {
        List<TranscriptSegment> segments = new ArrayList<>();
        String[] lines = rawText == null ? new String[0] : rawText.split("\\R");
        int seq = 0;
        for (String line : lines) {
            String text = line.trim();
            if (text.isEmpty()) {
                continue;
            }
            seq++;
            Matcher matcher = SPEAKER_LINE.matcher(text);
            TranscriptSegment segment = new TranscriptSegment();
            segment.setMeetingId(meetingId);
            segment.setRefCode("P" + seq);
            segment.setSeq(seq);
            segment.setStartMs((seq - 1) * 30000);
            if (matcher.matches()) {
                segment.setSpeaker(matcher.group(1).trim());
                segment.setContent(matcher.group(2).trim());
            } else {
                segment.setSpeaker("发言人");
                segment.setContent(text);
            }
            segments.add(segment);
            if (seq >= 200) {
                break;
            }
        }
        if (segments.isEmpty()) {
            TranscriptSegment segment = new TranscriptSegment();
            segment.setMeetingId(meetingId);
            segment.setRefCode("P1");
            segment.setSeq(1);
            segment.setStartMs(0);
            segment.setSpeaker("发言人");
            segment.setContent(rawText == null ? "" : rawText.trim());
            segments.add(segment);
        }
        return segments;
    }
}
