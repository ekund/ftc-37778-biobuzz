package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.Range;

import android.util.Size;

import org.firstinspires.ftc.robotcore.external.hardware.camera.BuiltinCameraDirection;
import org.firstinspires.ftc.robotcore.external.hardware.camera.WebcamName;
import org.firstinspires.ftc.vision.VisionPortal;
import org.firstinspires.ftc.vision.apriltag.AprilTagClusterDetection;
import org.firstinspires.ftc.vision.apriltag.AprilTagDetection;
import org.firstinspires.ftc.vision.apriltag.AprilTagProcessor;
import org.firstinspires.ftc.vision.apriltag.AprilTagSingleDetection;

import java.util.List;

@TeleOp
public class REVStarterBotJava2026 extends LinearOpMode {

    private static final boolean USE_WEBCAM = true;  // true for webcam, false for built-in camera

    // Target AprilTag pose constants (XYZ 1.5, 67.5, -8.3 in; PRY 18.1, -175.6, 0.9 deg; RBE 67.6, -1.3, -7.0)
    private static final double DESIRED_DISTANCE = 67.6; // Desired Range to AprilTag in inches
    private static final double DESIRED_X        = 1.5;  // Desired lateral X position in inches
    private static final double DESIRED_BEARING  = -1.3; // Desired Bearing in degrees
    private static final double DESIRED_YAW      = 0.9;  // Desired Yaw in degrees

    // Gain settings for automatic approach
    private static final double SPEED_GAIN  = 0.03;   // Forward speed control gain
    private static final double STRAFE_GAIN = 0.04;   // Strafe speed control gain
    private static final double TURN_GAIN   = 0.02;   // Turn control gain

    private static final double MAX_AUTO_SPEED  = 0.5;  // Max auto forward/reverse speed limit
    private static final double MAX_AUTO_STRAFE = 0.5;  // Max auto strafe speed limit
    private static final double MAX_AUTO_TURN   = 0.3;  // Max auto turn speed limit

    private static final int DESIRED_TAG_ID = -1;     // -1 for any AprilTag, or specify tag ID (e.g., 1)

    private DcMotor intakeMotor;
    private DcMotor flywheel;
    private CRServo crServo;
    private Servo pollenServo;
    private DcMotor leftFrontDrive;
    private DcMotor leftBackDrive;
    private DcMotor rightFrontDrive;
    private DcMotor rightBackDrive;

    private AprilTagProcessor aprilTag;
    private VisionPortal visionPortal;

    private boolean targetFound  = false;
    private double targetX       = 0;
    private double targetRange   = 0;
    private double targetBearing = 0;
    private double targetYaw     = 0;
    private int targetID         = -1;

    // Setting our velocity targets. These values are in ticks per second!
    private static final int bankVelocity = 1600;
    private static final int farVelocity = 1900;
    private static final int maxVelocity = 2200;
    private static final int targetVelocity = 1160;

    /**
     * The section below contains the iterative OpMode for the robot to operate so
     * long as "Stop" has not been pressed OR communication to the Driver Station
     * has not been lost.
     */
    @Override
    public void runOpMode() {
        intakeMotor = hardwareMap.get(DcMotor.class, "intakeMotor");
        flywheel = hardwareMap.get(DcMotor.class, "flywheel");
        crServo = hardwareMap.get(CRServo.class, "crServo");
        pollenServo = hardwareMap.get(Servo.class, "pollenServo");
        leftFrontDrive = hardwareMap.get(DcMotor.class, "fl");
        leftBackDrive = hardwareMap.get(DcMotor.class, "bl");
        rightFrontDrive = hardwareMap.get(DcMotor.class, "fr");
        rightBackDrive = hardwareMap.get(DcMotor.class,"br");

        // Setting up motors and variables
        leftFrontDrive.setDirection(DcMotor.Direction.REVERSE);
        leftBackDrive.setDirection(DcMotor.Direction.REVERSE);
        rightFrontDrive.setDirection(DcMotor.Direction.FORWARD);
        rightBackDrive.setDirection(DcMotor.Direction.FORWARD);
        flywheel.setMode(DcMotor.RunMode.RUN_USING_ENCODER);

        // Initialize AprilTag vision portal the easy way
        initAprilTag();

        waitForStart();
        if (opModeIsActive()) {
            // Ensures the servo is up. Runs once after "Play" is pressed.
            pollenServo.setPosition(.6);
            // Loop for the OpMode containing the functions
            while (opModeIsActive()) {
                detectAprilTags();
                intakeControls();
                pollenPoker();
                driving();
                flywheelControls();

                // Allows for velocity to be seen on the Driver Station
                telemetry.addData("Flywheel Velocity", ((DcMotorEx) flywheel).getVelocity());
                telemetry.update();
            }
        }

        // Save CPU resources when camera is no longer needed
        if (visionPortal != null) {
            visionPortal.close();
        }
    }

//Below are the individual functions, also called methods, for each system.

    /**
     * Initialize the AprilTag processor and VisionPortal with standard 640x480 resolution & calibration.
     */
    private void initAprilTag() {
        // Create AprilTag processor with standard FTC camera lens intrinsics (fx, fy, cx, cy)
        aprilTag = new AprilTagProcessor.Builder()
                .setLensIntrinsics(578.272, 578.272, 402.145, 221.506)
                .build();

        if (USE_WEBCAM) {
            visionPortal = new VisionPortal.Builder()
                    .setCamera(hardwareMap.get(WebcamName.class, "Webcam 1"))
                    .setCameraResolution(new Size(640, 480))
                    .addProcessor(aprilTag)
                    .build();
        } else {
            visionPortal = new VisionPortal.Builder()
                    .setCamera(BuiltinCameraDirection.BACK)
                    .setCameraResolution(new Size(640, 480))
                    .addProcessor(aprilTag)
                    .build();
        }
    }

    /**
     * Process AprilTag detections and update target tracking information.
     */
    private void detectAprilTags() {
        targetFound = false;
        List<AprilTagDetection> currentDetections = aprilTag.getDetections();
        telemetry.addData("# AprilTags Detected", currentDetections.size());

        for (AprilTagDetection detection : currentDetections) {
            if (detection instanceof AprilTagSingleDetection) {
                AprilTagSingleDetection singleDet = (AprilTagSingleDetection) detection;

                if (singleDet.metadata != null && (DESIRED_TAG_ID < 0 || singleDet.id == DESIRED_TAG_ID)) {
                    targetFound = true;
                    targetID = singleDet.id;
                    targetX = singleDet.ftcPose.x;
                    targetRange = singleDet.ftcPose.range;
                    targetBearing = singleDet.ftcPose.bearing;
                    targetYaw = singleDet.ftcPose.yaw;

                    telemetry.addLine(String.format("\n==== (ID %d) %s", singleDet.id, singleDet.metadata.name));
                    telemetry.addLine(String.format("X: %6.1f in | Range: %6.1f in | Bearing: %6.1f deg | Yaw: %6.1f deg", targetX, targetRange, targetBearing, targetYaw));
                    break;
                }
            } else {
                AprilTagClusterDetection clusterDet = (AprilTagClusterDetection) detection;
                targetFound = true;
                targetID = -1;
                targetX = clusterDet.ftcPose.x;
                targetRange = clusterDet.ftcPose.range;
                targetBearing = clusterDet.ftcPose.bearing;
                targetYaw = clusterDet.ftcPose.yaw;

                telemetry.addLine(String.format("\n==== Tag Cluster (%s)", clusterDet.metadata.name));
                telemetry.addLine(String.format("X: %6.1f in | Range: %6.1f in | Bearing: %6.1f deg | Yaw: %6.1f deg", targetX, targetRange, targetBearing, targetYaw));
                break;
            }
        }

        if (!targetFound) {
            telemetry.addData("AprilTag", "No target found");
        }
    }

    /**
     * Intake Controls
     * This function contains the controls for the intake system using the Core Hex.
     */
    private void intakeControls() {
        // Intake in and out
        if (gamepad1.right_bumper) {
            intakeMotor.setPower(1);
        } else if (gamepad1.right_trigger_pressed) {
            intakeMotor.setPower(-1);
        } else {
            intakeMotor.setPower(0);
        }
    }

    /**
     * Controls for the Pollen poking servo
     * This function contains the code for the servo powered pollen poker on the front of the robot.
     */
    private void pollenPoker() {
        // Servo control for poking out pollen
        if (gamepad1.crossWasPressed()) {
            pollenServo.setPosition(0.6);
        } else if (gamepad1.circleWasPressed()) {
            pollenServo.setPosition(1);
        }
    }

    /**
     * Controls for Arcade Drive & Automatic AprilTag Alignment
     */
    private void driving() {
        double max;
        double axial;
        double lateral;
        double yaw;

        // Auto align to AprilTag when Left Trigger is pulled
        if (gamepad1.left_trigger > 0.1 && targetFound) {
            // Determine distance (range), heading (bearing), and lateral (x) errors relative to desired target pose
            double rangeError   = targetRange - DESIRED_DISTANCE;
            double headingError = targetBearing - DESIRED_BEARING;
            double strafeError  = targetX - DESIRED_X;

            // Calculate auto movement powers based on error gains
            axial   = Range.clip(rangeError * SPEED_GAIN, -MAX_AUTO_SPEED, MAX_AUTO_SPEED);
            yaw     = Range.clip(headingError * TURN_GAIN, -MAX_AUTO_TURN, MAX_AUTO_TURN);
            lateral = Range.clip(strafeError * STRAFE_GAIN, -MAX_AUTO_STRAFE, MAX_AUTO_STRAFE);

            telemetry.addData("Auto-Aligning", "Tag ID %d | Range Err: %5.1f in | X Err: %5.1f in", targetID, rangeError, strafeError);
        } else {
            // Manual Driving Controls via joysticks
            if (gamepad1.left_stick_y + gamepad1.left_stick_x + gamepad1.right_stick_x == 0) {
                // POV Mode uses left joystick to go forward & strafe, and right joystick to rotate.
                axial = -gamepad2.left_stick_y;  // Note: pushing stick forward gives negative value
                lateral = gamepad2.left_stick_x;
                yaw = gamepad2.right_stick_x;
            } else {
                // POV Mode uses left joystick to go forward & strafe, and right joystick to rotate.
                axial = -1 * gamepad1.left_stick_y;  // Note: pushing stick forward gives negative value
                lateral = 1 * gamepad1.left_stick_x;
                yaw = 1 * gamepad1.right_stick_x;
            }
        }

        telemetry.addData("Back Left Motor variable", axial - lateral + yaw);

        // Combine the joystick requests for each axis-motion to determine each wheel's power.
        double leftFrontPower = axial + lateral + yaw;
        double rightFrontPower = axial - lateral - yaw;
        double leftBackPower = axial - lateral + yaw;
        double rightBackPower = axial + lateral - yaw;

        // Normalize the values so no wheel power exceeds 100%
        max = Math.max(Math.abs(leftFrontPower), Math.abs(rightFrontPower));
        max = Math.max(max, Math.abs(leftBackPower));
        max = Math.max(max, Math.abs(rightBackPower));

        if (max > 1.0) {
            leftFrontPower /= max;
            rightFrontPower /= max;
            leftBackPower /= max;
            rightBackPower /= max;
        }

        // Send calculated power to wheels
        leftFrontDrive.setPower(leftFrontPower);
        rightFrontDrive.setPower(rightFrontPower);
        leftBackDrive.setPower(leftBackPower);
        rightBackDrive.setPower(rightBackPower);
    }

    /**
     * Controls for the flywheel - manual and auto sequence
     * This function contains the controls for the flywheel system.
     */
    private void flywheelControls() {
        if (gamepad1.triangle) {
            // Manual control for flywheel motor
            ((DcMotorEx) flywheel).setVelocity(targetVelocity);
        } else if (gamepad1.square) {
            // Reverse flywheel
            flywheel.setPower(-0.55);
        } else if (gamepad1.left_bumper) {
            ((DcMotorEx) flywheel).setVelocity(targetVelocity);
            // Auto feed into flywheel if within a set velocity range
            if (((DcMotorEx) flywheel).getVelocity() >= targetVelocity - 20 && ((DcMotorEx) flywheel).getVelocity() <= targetVelocity + 20) {
                crServo.setPower(1);
            }
        } else if (gamepad1.dpad_up) {
            // Manual control for feeder servo
            crServo.setPower(1);
        } else if (gamepad1.dpad_down) {
            // Reverse feeder
            crServo.setPower(-1);
        } else {
            // Turn off servo and motor when gamepad is not active
            flywheel.setPower(0);
            crServo.setPower(0);
        }
    }
}
