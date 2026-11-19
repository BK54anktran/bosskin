import 'face_camera_utils.dart';

bool faceCameraSupported() => false;

FaceCameraController createFaceCameraController() =>
    throw const FaceCameraException('unsupported');
