import { FACE_SIGNAL_CONFIG } from './face-signal-config.js'
import { detectEyeOpenness } from './face-eye-detection.js'

function wait(ms) {
  return new Promise((resolve) => window.setTimeout(resolve, ms))
}

export async function verifyCameraFace(stream) {
  const video = document.createElement('video')
  video.muted = true
  video.playsInline = true
  video.srcObject = stream

  let landmarker
  try {
    await video.play()
    if (video.readyState < HTMLMediaElement.HAVE_CURRENT_DATA) {
      await new Promise((resolve, reject) => {
        const timeout = window.setTimeout(() => reject(new Error('Camera frame timed out')), 5_000)
        video.addEventListener('loadeddata', () => {
          window.clearTimeout(timeout)
          resolve()
        }, { once: true })
        video.addEventListener('error', () => {
          window.clearTimeout(timeout)
          reject(new Error('Camera frame could not be read'))
        }, { once: true })
      })
    }
    const { FaceLandmarker, FilesetResolver } = await import('@mediapipe/tasks-vision')
    const vision = await FilesetResolver.forVisionTasks(FACE_SIGNAL_CONFIG.wasmBaseUrl)
    landmarker = await FaceLandmarker.createFromOptions(vision, {
      baseOptions: { modelAssetPath: FACE_SIGNAL_CONFIG.modelAssetPath },
      runningMode: 'VIDEO',
      numFaces: 2,
    })
    let faceCount = 0
    let eyeReadiness = null
    for (let sample = 0; sample < 5; sample += 1) {
      const result = landmarker.detectForVideo(video, performance.now())
      faceCount = result.faceLandmarks?.length ?? 0
      if (faceCount > 0) {
        eyeReadiness = detectEyeOpenness(result.faceLandmarks[0], FACE_SIGNAL_CONFIG.eyeOpenRatio)
        if (eyeReadiness?.bothEyesOpen) return { ready: true, faceCount, eyesOpen: true }
      }
      if (sample < 4) await wait(200)
    }
    if (faceCount === 0) {
      return {
        ready: false,
        reason: 'FACE_NOT_DETECTED',
        message: 'Chưa nhận diện được khuôn mặt. Hãy nhìn thẳng vào camera, đủ sáng và thử lại.',
      }
    }
    return {
      ready: false,
      reason: eyeReadiness ? 'EYES_CLOSED' : 'EYES_NOT_DETECTED',
      message: eyeReadiness
        ? 'Hãy mở rõ cả hai mắt, nhìn vào camera và thử lại.'
        : 'Chưa nhận diện rõ cả hai mắt. Hãy nhìn thẳng vào camera, đủ sáng và thử lại.',
    }
  } catch {
    return {
      ready: false,
      reason: 'FACE_CHECK_UNAVAILABLE',
      message: 'Không thể khởi tạo kiểm tra khuôn mặt. Hãy kiểm tra mạng, camera và thử lại.',
    }
  } finally {
    landmarker?.close()
    video.pause()
    video.srcObject = null
  }
}
