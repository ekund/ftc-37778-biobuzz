package org.firstinspires.ftc.teamcode;

import android.util.Size;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.qualcomm.robotcore.util.Range;

import org.firstinspires.ftc.robotcore.external.hardware.camera.WebcamName;
import org.firstinspires.ftc.vision.VisionPortal;
import org.firstinspires.ftc.vision.apriltag.AprilTagClusterDetection;
import org.firstinspires.ftc.vision.apriltag.AprilTagDetection;
import org.firstinspires.ftc.vision.apriltag.AprilTagProcessor;
import org.firstinspires.ftc.vision.apriltag.AprilTagSingleDetection;

import java.util.List;

@Autonomous
public class REVStarterBotJavaAuto2026 extends LinearOpMode {

    // Hardware and shooting settings match BioBuzz's TeleOp.
    private DcMotorEx flywheel;
    private Servo pollenServo;
    private CRServo crServo;
    private DcMotor intakeMotor;
    private DcMotor leftFrontDrive, leftBackDrive, rightFrontDrive, rightBackDrive;
    private AprilTagProcessor aprilTag;
    private VisionPortal visionPortal;

    private static final int TARGET_VELOCITY = 1160; // ticks/second
    private static final int VELOCITY_TOLERANCE = 20;
    private static final double POLLEN_REST_POSITION = 0.6;
    private static final long START_DELAY_MS = 0;
    private static final double CLEAR_WALL_POWER = 0.25; // positive = forward in TeleOp; verify starting orientation
    private static final long CLEAR_WALL_MS = 700;
    private static final double ALIGN_TIMEOUT_SECONDS = 6;
    private static final double MAX_FRAME_AGE_MS = 300;
    private static final double SHOOT_SECONDS = 15;
    private static final double AUTO_LIMIT_SECONDS = 29;

    // Copied from the current TeleOp. Confirm these pose values on the field.
    private static final boolean USE_APRILTAG_ALIGNMENT = true;
    private static final int DESIRED_TAG_ID = -1; // Set the correct goal tag ID when known; -1 accepts any valid tag/cluster.
    private static final double DESIRED_DISTANCE = 69.4;
    private static final double DESIRED_X = -12.2;
    private static final double DESIRED_BEARING = 10.2;
    private static final double SPEED_GAIN = 0.03;
    private static final double STRAFE_GAIN = 0.04;
    private static final double TURN_GAIN = 0.02;
    private static final double MAX_AUTO_SPEED = 0.5;
    private static final double MAX_AUTO_STRAFE = 0.5;
    private static final double MAX_AUTO_TURN = 0.3;
    private static final double DEADBAND = 0.5;
    private final ElapsedTime matchTimer = new ElapsedTime();

    @Override
    public void runOpMode() {
        leftFrontDrive = hardwareMap.get(DcMotor.class, "fl");
        leftBackDrive = hardwareMap.get(DcMotor.class, "bl");
        rightFrontDrive = hardwareMap.get(DcMotor.class, "fr");
        rightBackDrive = hardwareMap.get(DcMotor.class, "br");
        flywheel = hardwareMap.get(DcMotorEx.class, "flywheel");
        pollenServo = hardwareMap.get(Servo.class, "pollenServo");
        crServo = hardwareMap.get(CRServo.class, "crServo");
        intakeMotor = hardwareMap.get(DcMotor.class, "intakeMotor");

        leftFrontDrive.setDirection(DcMotor.Direction.REVERSE);
        leftBackDrive.setDirection(DcMotor.Direction.REVERSE);
        rightFrontDrive.setDirection(DcMotor.Direction.FORWARD);
        rightBackDrive.setDirection(DcMotor.Direction.FORWARD);

        // Explicitly use power control for mecanum drive and brake when stopped.
        for (DcMotor motor : new DcMotor[]{leftFrontDrive, leftBackDrive, rightFrontDrive, rightBackDrive}) {
            motor.setPower(0);
            motor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
            motor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        }
        intakeMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        flywheel.setMode(DcMotor.RunMode.RUN_USING_ENCODER);

        stopDrive();
        stopShooter();
        try {
            if (USE_APRILTAG_ALIGNMENT) {
                aprilTag = new AprilTagProcessor.Builder()
                        .setLensIntrinsics(578.272, 578.272, 402.145, 221.506)
                        .build();
                visionPortal = new VisionPortal.Builder()
                        .setCamera(hardwareMap.get(WebcamName.class, "Webcam 1"))
                        .setCameraResolution(new Size(640, 480))
                        .addProcessor(aprilTag)
                        .build();
            }

            telemetry.addLine("BioBuzz autonomous ready");
            telemetry.update();
            waitForStart();
            if (!opModeIsActive()) return;
            matchTimer.reset();
            pollenServo.setPosition(POLLEN_REST_POSITION);

            // Optional start delay. Keep the whole routine within the auto period.
            ElapsedTime timer = new ElapsedTime();
            while (canRun() && timer.milliseconds() < START_DELAY_MS) idle();

            // Clear the starting wall, then stop before aligning.
            timer.reset();
            while (canRun() && timer.milliseconds() < CLEAR_WALL_MS) {
                drive(CLEAR_WALL_POWER, 0, 0);
                idle();
            }
            stopDrive();

            // Do not shoot if alignment is enabled but the goal cannot be acquired.
            if (USE_APRILTAG_ALIGNMENT && canRun() && !alignToTag()) {
                telemetry.addLine("Alignment failed or timed out; skipping shooting.");
                telemetry.update();
                return;
            }

            if (canRun()) shootPreloads();
        } finally {
            stopDrive();
            stopShooter();
            if (visionPortal != null) visionPortal.close();
        }
    }

    private boolean canRun() {
        return opModeIsActive() && matchTimer.seconds() < AUTO_LIMIT_SECONDS;
    }

    // Mecanum drive math from BioBuzz's TeleOp.
    private void drive(double axial, double lateral, double yaw) {
        double fl = axial + lateral + yaw;
        double fr = axial - lateral - yaw;
        double bl = axial - lateral + yaw;
        double br = axial + lateral - yaw;
        double max = Math.max(1.0, Math.max(Math.max(Math.abs(fl), Math.abs(fr)),
                Math.max(Math.abs(bl), Math.abs(br))));
        leftFrontDrive.setPower(fl / max);
        rightFrontDrive.setPower(fr / max);
        leftBackDrive.setPower(bl / max);
        rightBackDrive.setPower(br / max);
    }

    private void stopDrive() {
        drive(0, 0, 0);
    }

    // Return range, lateral X and bearing of a valid single tag or cluster.
    private double[] getTargetPose(List<AprilTagDetection> detections) {
        for (AprilTagDetection detection : detections) {
            if (detection instanceof AprilTagSingleDetection) {
                AprilTagSingleDetection tag = (AprilTagSingleDetection) detection;
                if (tag.ftcPose != null && (DESIRED_TAG_ID == -1 || tag.id == DESIRED_TAG_ID)
                        && validPose(tag.ftcPose.range, tag.ftcPose.x, tag.ftcPose.bearing)) {
                    return new double[]{tag.ftcPose.range, tag.ftcPose.x, tag.ftcPose.bearing};
                }
            } else if (detection instanceof AprilTagClusterDetection && DESIRED_TAG_ID == -1) {
                AprilTagClusterDetection cluster = (AprilTagClusterDetection) detection;
                if (cluster.ftcPose != null
                        && validPose(cluster.ftcPose.range, cluster.ftcPose.x, cluster.ftcPose.bearing)) {
                    return new double[]{cluster.ftcPose.range, cluster.ftcPose.x, cluster.ftcPose.bearing};
                }
            }
        }
        return null;
    }

    private boolean validPose(double range, double x, double bearing) {
        return range >= 10.0 && range <= 120.0 && Math.abs(x) <= 60.0
                && Double.isFinite(bearing);
    }

    private boolean alignToTag() {
        ElapsedTime timer = new ElapsedTime();
        ElapsedTime settled = new ElapsedTime();
        ElapsedTime lastFrame = new ElapsedTime();
        boolean onTarget = false;
        aprilTag.getFreshDetections(); // Discard any result from before alignment began.
        while (canRun() && timer.seconds() < ALIGN_TIMEOUT_SECONDS) {
            // The SDK returns null when no new frame is available. Do not use stale poses.
            List<AprilTagDetection> detections = aprilTag.getFreshDetections();
            if (lastFrame.milliseconds() > MAX_FRAME_AGE_MS) {
                stopDrive();
                onTarget = false;
            }
            if (detections == null) {
                if (lastFrame.milliseconds() > MAX_FRAME_AGE_MS) {
                    telemetry.addLine("No fresh camera frames; drivetrain stopped.");
                    telemetry.update();
                }
                sleep(10);
                continue;
            }
            lastFrame.reset();
            double[] pose = getTargetPose(detections);
            if (pose == null) {
                // Same safety lock as TeleOp: never move blindly to find a tag.
                stopDrive();
                onTarget = false;
                telemetry.addLine("Waiting for a valid AprilTag...");
            } else {
                double rangeError = pose[0] - DESIRED_DISTANCE;
                double strafeError = pose[1] - DESIRED_X;
                double headingError = pose[2] - DESIRED_BEARING;
                double axial = Math.abs(rangeError) < DEADBAND ? 0 :
                        Range.clip(rangeError * SPEED_GAIN, -MAX_AUTO_SPEED, MAX_AUTO_SPEED);
                double lateral = Math.abs(strafeError) < DEADBAND ? 0 :
                        Range.clip(-strafeError * STRAFE_GAIN, -MAX_AUTO_STRAFE, MAX_AUTO_STRAFE);
                double yaw = Math.abs(headingError) < DEADBAND ? 0 :
                        Range.clip(headingError * TURN_GAIN, -MAX_AUTO_TURN, MAX_AUTO_TURN);
                drive(axial, lateral, yaw);
                telemetry.addData("Range error", rangeError);
                telemetry.addData("Strafe error", strafeError);
                telemetry.addData("Bearing error", headingError);
                if (axial == 0 && lateral == 0 && yaw == 0) {
                    if (!onTarget) {
                        settled.reset();
                        onTarget = true;
                    }
                    if (settled.milliseconds() >= 250) return true;
                } else {
                    onTarget = false;
                }
            }
            telemetry.update();
            idle();
        }
        stopDrive();
        return false;
    }

    private void shootPreloads() {
        ElapsedTime timer = new ElapsedTime();
        flywheel.setVelocity(TARGET_VELOCITY);
        while (canRun() && timer.seconds() < SHOOT_SECONDS) {
            double velocity = flywheel.getVelocity();
            boolean ready = Math.abs(velocity - TARGET_VELOCITY) <= VELOCITY_TOLERANCE;
            // Feed only when the flywheel is at its shooting speed.
            crServo.setPower(ready ? 1 : 0);
            intakeMotor.setPower(ready ? 1 : 0);
            telemetry.addData("Flywheel velocity", velocity);
            telemetry.addData("Ready to feed", ready);
            telemetry.update();
            idle();
        }
        stopShooter();
    }

    private void stopShooter() {
        crServo.setPower(0);
        intakeMotor.setPower(0);
        flywheel.setPower(0);
    }
}
