package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.ElapsedTime;

@Autonomous(name = "Auto Shoot and Park", group = "Autonomous")
public class AutoShootAndPark extends LinearOpMode {

    private DcMotor leftFrontDrive = null;
    private DcMotor leftBackDrive = null;
    private DcMotor rightFrontDrive = null;
    private DcMotor rightBackDrive = null;

    private DcMotor flywheel;
    private CRServo crServo;
    private Servo pollenServo;
    private DcMotor intakeMotor;

    private static final int targetVelocity = 1160;

    @Override
    public void runOpMode() {
        leftFrontDrive  = hardwareMap.get(DcMotor.class, "fl");
        leftBackDrive   = hardwareMap.get(DcMotor.class, "bl");
        rightFrontDrive = hardwareMap.get(DcMotor.class, "fr");
        rightBackDrive  = hardwareMap.get(DcMotor.class, "br");

        flywheel    = hardwareMap.get(DcMotor.class, "flywheel");
        crServo     = hardwareMap.get(CRServo.class, "crServo");
        pollenServo = hardwareMap.get(Servo.class, "pollenServo");
        intakeMotor = hardwareMap.get(DcMotor.class, "intakeMotor");

        // Reverse left motors so positive power drives forward
        leftFrontDrive.setDirection(DcMotor.Direction.REVERSE);
        leftBackDrive.setDirection(DcMotor.Direction.REVERSE);
        rightFrontDrive.setDirection(DcMotor.Direction.FORWARD);
        rightBackDrive.setDirection(DcMotor.Direction.FORWARD);

        flywheel.setMode(DcMotor.RunMode.RUN_USING_ENCODER);

        waitForStart();

        if (opModeIsActive()) {
            // Ensure pollen servo poker is pointing up
            pollenServo.setPosition(0);

            // --- Shooting & Intake Sequence ---
            // 1. Shoot the ball for 3 seconds
            shootBall(3.0);

            // 2. Run the intake for 2 seconds
            runIntake(2.0);

            // 3. Shoot the ball for 3 seconds
            shootBall(3.0);

            // 4. Run the intake for 2 seconds
            runIntake(2.0);

            // 5. Shoot the ball for 3 seconds
            shootBall(3.0);

            // --- Driving & Park Sequence ---
            ElapsedTime autoTimer = new ElapsedTime();

            // Step 1: Drive Backwards for 1500 ms
            autoTimer.reset();
            while (autoTimer.milliseconds() <= 2800 && opModeIsActive()) {
                leftFrontDrive.setPower(-0.25);
                rightFrontDrive.setPower(-0.25);
                leftBackDrive.setPower(-0.25);
                rightBackDrive.setPower(-0.25);
            }

            // Pause between movements
            leftFrontDrive.setPower(0);
            rightFrontDrive.setPower(0);
            leftBackDrive.setPower(0);
            rightBackDrive.setPower(0);
            sleep(200);

            // Step 2: Strafe Right for 3000 ms (Mecanum Strafe Right: FL+, FR-, BL-, BR+)
            autoTimer.reset();
            while (autoTimer.milliseconds() <= 3200 && opModeIsActive()) {
                leftFrontDrive.setPower(0.35);
                rightFrontDrive.setPower(-0.35);
                leftBackDrive.setPower(-0.35);
                rightBackDrive.setPower(0.35);
            }

            // Pause between movements
            leftFrontDrive.setPower(0);
            rightFrontDrive.setPower(0);
            leftBackDrive.setPower(0);
            rightBackDrive.setPower(0);
            sleep(200);

            // Step 3: Drive Backwards for 4500 ms
            autoTimer.reset();
            while (autoTimer.milliseconds() <= 4500 && opModeIsActive()) {
                leftFrontDrive.setPower(-0.25);
                rightFrontDrive.setPower(-0.25);
                leftBackDrive.setPower(-0.25);
                rightBackDrive.setPower(-0.25);
            }
            // Pause between movements
            leftFrontDrive.setPower(0);
            rightFrontDrive.setPower(0);
            leftBackDrive.setPower(0);
            rightBackDrive.setPower(0);
            sleep(200);

            // Step 4: Drive Right into the loading zone
            autoTimer.reset();
            while (autoTimer.milliseconds() <= 200 && opModeIsActive()) {
                leftFrontDrive.setPower(0.35);
                rightFrontDrive.setPower(-0.35);
                leftBackDrive.setPower(-0.35);
                rightBackDrive.setPower(0.35);
            }


            // Stop all drivetrain motors at the end
            leftFrontDrive.setPower(0);
            rightFrontDrive.setPower(0);
            leftBackDrive.setPower(0);
            rightBackDrive.setPower(0);
        }
    }

    /**
     * Shoot ball sequence: runs flywheel at target velocity and rolls feeder crServo whenever flywheel velocity is fast enough (>= targetVelocity - 20).
     */
    private void shootBall(double seconds) {
        ElapsedTime timer = new ElapsedTime();
        timer.reset();

        while (timer.seconds() <= seconds && opModeIsActive()) {
            ((DcMotorEx) flywheel).setVelocity(targetVelocity);
            if (((DcMotorEx) flywheel).getVelocity() >= targetVelocity - 20) {
                crServo.setPower(1);
            } else {
                crServo.setPower(0);
            }
        }
        flywheel.setPower(0);
        crServo.setPower(0);
    }

    /**
     * Run intake motor sequence.
     */
    private void runIntake(double seconds) {
        ElapsedTime timer = new ElapsedTime();
        timer.reset();
        while (timer.seconds() <= seconds && opModeIsActive()) {
            intakeMotor.setPower(-1);
        }
        intakeMotor.setPower(0);
    }
}
