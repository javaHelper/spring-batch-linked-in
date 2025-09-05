package com.linkedin.batch;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootApplication
public class LinkedinBatchApplication {

    @Autowired
    public JobRepository jobRepository;
    @Autowired
    private PlatformTransactionManager manager;

    @Bean
    public Step givePackageToCustomerStep() {
        return new StepBuilder("givePackageToCustomer", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    System.out.println("## Given the package to the customer.");
                    return RepeatStatus.FINISHED;
                }, manager).build();
    }

    @Bean
    public Step driveToAddressStep() {
        return new StepBuilder("driveToAddressStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    System.out.println("## Successfully arrived at the address.");
                    return RepeatStatus.FINISHED;
                }, manager).build();
    }

    @Bean
    public Step packageItemStep() {
        return new StepBuilder("packageItemStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    String item = chunkContext.getStepContext().getJobParameters().get("item").toString();
                    String date = chunkContext.getStepContext().getJobParameters().get("run.date").toString();

                    System.out.printf("## The %s has been packaged on %s.%n", item, date);
                    return RepeatStatus.FINISHED;
                }, manager).build();
    }

    @Bean
    public Job deliverPackageJob() {
        return new JobBuilder("deliverPackageJob", jobRepository)
                .start(packageItemStep())
                .next(driveToAddressStep())
                .next(givePackageToCustomerStep())
                .build();
    }


    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(LinkedinBatchApplication.class, "item=Bag", "run.date(date)=2021/12/12");

        JobLauncher jobLauncher = context.getBean(JobLauncher.class);
        Job deliverPackageJob = context.getBean("deliverPackageJob", Job.class);

        try {
            JobExecution jobExecution = jobLauncher.run(deliverPackageJob, new JobParameters());
            System.out.println("STATUS :" + jobExecution.getStatus());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

}