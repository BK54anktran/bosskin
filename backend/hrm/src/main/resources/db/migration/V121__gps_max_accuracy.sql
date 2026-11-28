-- Sai số GPS tối đa (mét) khi tự chấm công có kiểm vị trí; trước đây cố định 150 m trong code.
ALTER TABLE companies ADD COLUMN gps_max_accuracy_meters INT NOT NULL DEFAULT 150;
