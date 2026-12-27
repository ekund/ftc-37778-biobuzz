package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.util.ElapsedTime;

@Autonomous(name = "Auto Move and Park Left", group = "Autonomous")
public class AutoMoveAndParkRight extends LinearOpMode {

    private DcMotor leftFrontDrive = null;
    private DcMotor leftBackDrive = null;
    private DcMotor rightFrontDrive = null;
    private DcMotor rightBackDrive = null;

    @Override
    public void runOpMode() {
        ElapsedTime autoTimer = new ElapsedTime();

        leftFrontDrive  = hardwareMap.get(DcMotor.class, "fl");
        leftBackDrive   = hardwareMap.get(DcMotor.class, "bl");
        rightFrontDrive = hardwareMap.get(DcMotor.class, "fr");
        rightBackDrive  = hardwareMap.get(DcMotor.class, "br");

        // Reverse left motors so positive power drives forward
        leftFrontDrive.setDirection(DcMotor.Direction.REVERSE);
        leftBackDrive.setDirection(DcMotor.Direction.REVERSE);
        rightFrontDrive.setDirection(DcMotor.Direction.FORWARD);
        rightBackDrive.setDirection(DcMotor.Direction.FORWARD);

        waitForStart();

        if (opModeIsActive()) {

            // Step 1: Drive Forward 6 inches (~250 ms at 0.25 power)
            autoTimer.reset();
            while (autoTimer.milliseconds() <= 500 && opModeIsActive()) {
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

            // Step 2: Strafe Right 6 inches (~350 ms at 0.35 power)
            // Mecanum Strafe Right: FL+, FR-, BL-, BR+
            autoTimer.reset();
            while (autoTimer.milliseconds() <= 700 && opModeIsActive()) {
                leftFrontDrive.setPower(-0.35);
                rightFrontDrive.setPower(0.35);
                leftBackDrive.setPower(0.35);
                rightBackDrive.setPower(-0.35);
            }

            // Step 3: Stop all drivetrain motors at the end
            leftFrontDrive.setPower(0);
            rightFrontDrive.setPower(0);
            leftBackDrive.setPower(0);
            rightBackDrive.setPower(0);
        }
    }
}
