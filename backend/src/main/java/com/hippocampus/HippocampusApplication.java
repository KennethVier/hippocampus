package com.hippocampus;

import java.util.Arrays;
import com.hippocampus.bootstrap.FigureReviewCommand;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class HippocampusApplication {

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("figure-review")) {
            FigureReviewCommand.run(Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        SpringApplication.run(HippocampusApplication.class, args);
    }
}
