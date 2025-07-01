# Q&A: TTS Double Playback Issue in Voice Command System

**Request ID:** AC2C1BCE-81E7-4C26-BA86-067DA71D1683
**Timestamp:** 2025-07-01 16:57

---

## Question

**User:**

> Now it works, but TTS reads the response twice. Please guide me to find the reason.

---

## Answer

**AI:**

### Root Cause

TTS is triggered twice because both the `VoiceManagerImpl` and the `ChatViewModel` are calling TTS for the same system command response.

- In `VoiceManagerImpl`, when a system command is recognized, it calls `speakResponse(response.text)`.
- In `ChatViewModel.sendVoiceMessage`, after receiving the system command response, it also calls `speakText(voiceResponse.text)`.

This results in the same text being spoken twice.

### Solution

Only one layer should handle TTS for system commands. The recommended approach is to let `VoiceManagerImpl` handle TTS, and remove the TTS call from the ViewModel.

#### Code Change

In `ChatViewModel.kt`, inside `sendVoiceMessage`, remove or comment out the following line:

```kotlin
speakText(voiceResponse.text)
```

Now, only `VoiceManagerImpl` will handle TTS for system command responses, and there will be no double playback.

---

## Commit Message (English)

```
fix: prevent double TTS playback for system voice commands

- Remove speakText call from ChatViewModel.sendVoiceMessage
- Let VoiceManagerImpl exclusively handle TTS for system command responses
- Ensures system command responses are only spoken once
```

---

## Full Q&A Context

### Q:
> 现在可以了，但是TTS读了两次，引导我找一下原因

### A:
> 很好，指令系统已经生效！  
> **TTS播报了两次**，这通常是因为**同一个回复被两处调用TTS**。我们来分析下原因：
>
> ...[see above for full answer]...

---

**This document was generated automatically according to the qa_doc_autosave rule.** 