package com.tik_market.ui.chat

import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.events.Event
import org.w3c.files.FileReader
import org.w3c.files.get

actual fun playChatSound() {
    window.asDynamic().eval("new Audio('https://assets.mixkit.co/active_storage/sfx/2358/2358-preview.mp3').play().catch(function(){});")
}

actual fun playAudio(url: String, onProgress: (Float) -> Unit, onCompletion: () -> Unit) {
    stopAudio()
    if (url.isBlank()) {
        onCompletion()
        return
    }

    if (url.startsWith("data:") || url.startsWith("blob:")) {
        val audio = window.asDynamic().Audio(url)
        window.asDynamic().__currentAudio = audio
        audio.ontimeupdate = {
            if (audio.duration > 0) onProgress((audio.currentTime as Double / audio.duration as Double).toFloat())
        }
        audio.onended = {
            onProgress(1.0f)
            onCompletion()
        }
        audio.onerror = { onCompletion() }
        audio.play().catch { onCompletion() }
        return
    }

    val playFunc = window.asDynamic().playAudioJs
    if (playFunc != null) {
        playFunc(url, onProgress, onCompletion)
    } else {
        window.fetch(url, js("{ headers: { 'bypass-tunnel-reminder': 'true' } }")).then { response ->
            if (!response.ok) throw Exception("HTTP ${response.status}")
            response.blob()
        }.then { blob ->
            val blobUrl = window.asDynamic().URL.createObjectURL(blob) as String
            val audio = window.asDynamic().Audio(blobUrl)
            window.asDynamic().__currentAudio = audio
            
            audio.ontimeupdate = {
                if (audio.duration > 0) onProgress((audio.currentTime as Double / audio.duration as Double).toFloat())
            }
            
            audio.onended = {
                onProgress(1.0f)
                onCompletion()
                window.asDynamic().URL.revokeObjectURL(blobUrl)
            }
            
            audio.onerror = { onCompletion() }
            audio.play().catch { onCompletion() }
        }.catch { onCompletion() }
    }
}

actual fun stopAudio() {
    val audio = window.asDynamic().__currentAudio
    if (audio != null) {
        try {
            audio.pause()
            audio.src = ""
        } catch (e: Exception) {}
        window.asDynamic().__currentAudio = null
    }
}

actual fun startVoiceRecording() {
    startVoiceRecordingJs()
}

actual fun pauseVoiceRecording() {}
actual fun resumeVoiceRecording() {}

actual fun stopVoiceRecording(onResult: (String?, Int) -> Unit) {
    stopVoiceRecordingJs(onResult)
}

private fun startVoiceRecordingJs() {
    window.asDynamic().eval("""
        window.__tikStartVoiceRecording = function() {
            const state = window;
            if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia || typeof MediaRecorder === 'undefined') {
                console.error('Audio recording is not supported by this browser.');
                state.__tikVoiceRecorderStart = Promise.resolve(null);
                return;
            }
            if (state.__tikVoiceRecorder || state.__tikVoiceRecorderStart) return;
            const pending = navigator.mediaDevices.getUserMedia({ audio: true })
                .then(stream => {
                    const candidates = ['audio/webm;codecs=opus', 'audio/webm', 'audio/ogg;codecs=opus', 'audio/mp4'];
                    const mimeType = candidates.find(type => MediaRecorder.isTypeSupported && MediaRecorder.isTypeSupported(type));
                    let recorder;
                    try {
                        recorder = mimeType ? new MediaRecorder(stream, { mimeType }) : new MediaRecorder(stream);
                    } catch (error) {
                        stream.getTracks().forEach(track => track.stop());
                        throw error;
                    }
                    state.__tikVoiceChunks = [];
                    state.__tikVoiceStream = stream;
                    state.__tikVoiceStartTime = Date.now();
                    state.__tikVoiceRecorder = recorder;
                    recorder.ondataavailable = event => {
                        if (event.data && event.data.size > 0) state.__tikVoiceChunks.push(event.data);
                    };
                    recorder.start();
                    return recorder;
                })
                .then(recorder => { state.__tikVoiceRecorderStart = null; return recorder; })
                .catch(error => {
                    console.error('Could not start voice recording:', error);
                    state.__tikVoiceRecorderStart = null;
                    return null;
                });
            state.__tikVoiceRecorderStart = pending;
        };
    """.trimIndent())
    window.asDynamic().__tikStartVoiceRecording()
}

private fun stopVoiceRecordingJs(callback: (String?, Int) -> Unit) {
    window.asDynamic().eval("""
        window.__tikStopVoiceRecording = function(callback) {
            const state = window;
            const pending = state.__tikVoiceRecorderStart;
            Promise.resolve(pending).then(startedRecorder => {
                const recorder = startedRecorder || state.__tikVoiceRecorder;
                if (!recorder || recorder.state === 'inactive') {
                    state.__tikVoiceRecorderStart = null;
                    callback(null, 0);
                    return;
                }
                recorder.onstop = () => {
                    const chunks = state.__tikVoiceChunks || [];
                    const mimeType = recorder.mimeType || (chunks[0] && chunks[0].type) || 'audio/webm';
                    const blob = new Blob(chunks, { type: mimeType });
                    const duration = Math.max(0, Math.round((Date.now() - (state.__tikVoiceStartTime || Date.now())) / 1000));
                    const cleanup = () => {
                        try { (state.__tikVoiceStream || recorder.stream).getTracks().forEach(track => track.stop()); } catch (e) {}
                        state.__tikVoiceRecorder = null;
                        state.__tikVoiceRecorderStart = null;
                        state.__tikVoiceStream = null;
                        state.__tikVoiceChunks = [];
                        state.__tikVoiceStartTime = 0;
                    };
                    const reader = new FileReader();
                    reader.onload = () => { const dataUrl = reader.result; cleanup(); callback(dataUrl, duration); };
                    reader.onerror = () => { cleanup(); callback(null, 0); };
                    reader.readAsDataURL(blob);
                };
                try { recorder.stop(); } catch (e) { callback(null, 0); }
            }).catch(error => {
                console.error('Could not stop voice recording:', error);
                state.__tikVoiceRecorderStart = null;
                callback(null, 0);
            });
        };
    """.trimIndent())
    window.asDynamic().__tikStopVoiceRecording(callback)
}

actual fun pickImage(onResult: (String?) -> Unit) {
    val input = document.createElement("input") as HTMLInputElement
    input.type = "file"
    input.accept = "image/*"
    input.onchange = {
        val file = input.files?.get(0)
        if (file != null) {
            val reader = FileReader()
            reader.onload = {
                onResult(reader.result.toString())
            }
            reader.readAsDataURL(file)
        } else {
            onResult(null)
        }
    }
    input.click()
}

actual fun takePhoto(onResult: (String?) -> Unit) {
    val input = document.createElement("input") as HTMLInputElement
    input.type = "file"
    input.accept = "image/*"
    input.setAttribute("capture", "environment")
    input.onchange = {
        val file = input.files?.get(0)
        if (file != null) {
            val reader = FileReader()
            reader.onload = {
                onResult(reader.result.toString())
            }
            reader.readAsDataURL(file)
        } else {
            onResult(null)
        }
    }
    input.click()
}

actual fun pickFile(onResult: (String?) -> Unit) {
    val input = document.createElement("input") as HTMLInputElement
    input.type = "file"
    input.multiple = false
    var cancelled = true
    
    val onFocus = { _: Event ->
        window.setTimeout({
            if (cancelled) onResult(null)
        }, 500)
    }
    
    input.onchange = {
        cancelled = false
        val file = input.files?.get(0)
        if (file != null) {
            val reader = FileReader()
            reader.onload = {
                onResult(reader.result.toString())
            }
            reader.onerror = {
                onResult(null)
            }
            reader.readAsDataURL(file)
        } else {
            onResult(null)
        }
    }
    
    window.addEventListener("focus", onFocus.unsafeCast<(Event) -> Unit>())
    input.click()
}

actual fun openUrl(url: String) {
    val a = document.createElement("a") as HTMLAnchorElement
    a.href = url
    a.target = "_blank"
    a.rel = "noopener noreferrer"
    document.body?.appendChild(a)
    a.click()
    window.setTimeout({ document.body?.removeChild(a) }, 100)
}

actual fun startSpeechToText(onResult: (String) -> Unit) {
    val recognition = window.asDynamic().eval("""
        (function() {
            const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
            if (!SpeechRecognition) return null;
            const rec = new SpeechRecognition();
            rec.lang = 'fr-FR';
            rec.continuous = false;
            rec.interimResults = false;
            return rec;
        })()
    """)
    
    if (recognition != null) {
        recognition.onresult = { event: dynamic ->
            val text = event.results[0][0].transcript as String
            onResult(text)
        }
        recognition.onerror = { e: dynamic ->
            println("Speech recognition error: " + e.error)
            onResult("")
        }
        recognition.start()
    } else {
        window.alert("La reconnaissance vocale n'est pas supportée sur ce navigateur.")
        onResult("")
    }
}
