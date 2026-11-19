/* Cầu nối chấm công khuôn mặt (V89, cách A): mở camera + tính vector 128 chiều NGAY TRÊN TRÌNH DUYỆT bằng face-api.js
 * (tự host ở face/, không gọi CDN). Chỉ gửi vector lên máy chủ — ảnh không rời máy. Thư viện + mô hình chỉ nạp khi cần.
 * Phiên bản mô hình phải khớp FACE_MODEL_VERSION của máy chủ (mặc định faceapi-128-v1); đổi mô hình thì đổi cả hai. */
(function () {
  var MODEL_VERSION = 'faceapi-128-v1';
  var BASE = 'face/';
  var loading = null;

  function loadScript(src) {
    return new Promise(function (resolve, reject) {
      var s = document.createElement('script');
      s.src = src;
      s.onload = resolve;
      s.onerror = function () { reject(new Error('script')); };
      document.head.appendChild(s);
    });
  }

  function load() {
    if (loading) return loading;
    loading = (window.faceapi ? Promise.resolve() : loadScript(BASE + 'face-api.js'))
      .then(function () {
        var uri = BASE + 'models';
        return Promise.all([
          faceapi.nets.tinyFaceDetector.loadFromUri(uri),
          faceapi.nets.faceLandmark68TinyNet.loadFromUri(uri),
          faceapi.nets.faceRecognitionNet.loadFromUri(uri)
        ]);
      })
      .catch(function (e) { loading = null; throw e; });
    return loading;
  }

  window.bosskinFace = {
    modelVersion: MODEL_VERSION,
    supported: function () {
      return !!(navigator.mediaDevices && navigator.mediaDevices.getUserMedia);
    },
    load: load,
    start: function (video) {
      return navigator.mediaDevices
        .getUserMedia({ video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } }, audio: false })
        .then(function (stream) {
          video.srcObject = stream;
          video.muted = true;
          video.setAttribute('playsinline', '');
          return video.play();
        });
    },
    stop: function (video) {
      var s = video.srcObject;
      if (s) s.getTracks().forEach(function (t) { t.stop(); });
      video.srcObject = null;
    },
    /* Chụp khung hình hiện tại thành JPEG nhỏ (tối đa 320 px bề rộng, chất lượng 0,7) → chuỗi base64 (không có tiền tố data URL), '' khi chưa có hình. */
    snapshot: function (video) {
      var w = video.videoWidth, h = video.videoHeight;
      if (!w || !h) return '';
      var scale = Math.min(1, 320 / w);
      var c = document.createElement('canvas');
      c.width = Math.round(w * scale);
      c.height = Math.round(h * scale);
      c.getContext('2d').drawImage(video, 0, 0, c.width, c.height);
      var url = c.toDataURL('image/jpeg', 0.7);
      var i = url.indexOf(',');
      return i < 0 ? '' : url.substring(i + 1);
    },
    /* Trả chuỗi JSON: {"found":false} hoặc {"found":true,"size":<tỉ lệ rộng khuôn mặt/khung hình>,"embedding":[128 số]} */
    detect: function (video) {
      if (video.readyState < 2) return Promise.resolve('{"found":false}');
      var opts = new faceapi.TinyFaceDetectorOptions({ inputSize: 224, scoreThreshold: 0.5 });
      return faceapi.detectSingleFace(video, opts).withFaceLandmarks(true).withFaceDescriptor().then(function (r) {
        if (!r) return '{"found":false}';
        var w = video.videoWidth || 1;
        return JSON.stringify({ found: true, size: r.detection.box.width / w, embedding: Array.prototype.slice.call(r.descriptor) });
      });
    }
  };
})();
