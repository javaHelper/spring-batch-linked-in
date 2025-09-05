package com.linkedin.batch;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.StepContribution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.batch.core.job.builder.FlowBuilder;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.flow.Flow;
import org.springframework.batch.core.job.flow.JobExecutionDecider;
import org.springframework.batch.core.job.flow.support.SimpleFlow;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootApplication
public class LinkedinBatchApplication {

    @Autowired
    public JobRepository jobRepository;

    @Autowired
    public PlatformTransactionManager manager;

    @Bean
    public JobExecutionDecider decider() {
        return new DeliveryDecider();
    }

    @Bean
    public JobExecutionDecider receiptDecider() {
        return new ReceiptDecider();
    }

    @Bean
    public StepExecutionListener selectFlowerListener() {
        return new FlowersSelectionStepExecutionListener();
    }

    @Bean
    public Step nestedBillingJobStep() {
        return new StepBuilder("nestedBillingJobStep", jobRepository)
                .job(billingJob())
                .build();
    }

    @Bean
    public Step sendInvoiceStep() {
        return new StepBuilder("invoiceStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Invoice is sent to the customer");
                        return RepeatStatus.FINISHED;
                    }
                }, manager)
                .build();
    }

    @Bean
    public Flow billingFlow() {
        return new FlowBuilder<SimpleFlow>("billingFlow").start(sendInvoiceStep()).build();
    }

    @Bean
    public Job billingJob() {
        return new JobBuilder("billingJob", jobRepository)
                .start(sendInvoiceStep())
                .build();
    }

    @Bean
    public Flow deliveryFlow() {
        return new FlowBuilder<SimpleFlow>("deliveryFlow").start(driveToAddressStep())
                .on("FAILED").fail()
                .from(driveToAddressStep())
                .on("*").to(decider())
                .on("PRESENT").to(givePackageToCustomerStep())
                .next(receiptDecider()).on("CORRECT").to(thankCustomerStep())
                .from(receiptDecider()).on("INCORRECT").to(refundStep())
                .from(decider())
                .on("NOT_PRESENT").to(leaveAtDoorStep()).build();

    }

    @Bean
    public Step selectFlowersStep() {
        return new StepBuilder("selectFlowersStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Gathering flowers for order.");
                        return RepeatStatus.FINISHED;
                    }

                }, manager)
                .listener(selectFlowerListener()).build();
    }

    @Bean
    public Step removeThornsStep() {
        return new StepBuilder("removeThornsStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Remove thorns from roses.");
                        return RepeatStatus.FINISHED;
                    }

                }, manager)
                .build();
    }

    @Bean
    public Step arrangeFlowersStep() {
        return new StepBuilder("arrangeFlowersStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Arranging flowers for order.");
                        return RepeatStatus.FINISHED;
                    }

                }, manager)
                .build();
    }

    @Bean
    public Job prepareFlowers() {
        return new JobBuilder("prepareFlowersJob", jobRepository)
                .start(selectFlowersStep())
                .on("TRIM_REQUIRED").to(removeThornsStep()).next(arrangeFlowersStep())
                .from(selectFlowersStep())
                .on("NO_TRIM_REQUIRED").to(arrangeFlowersStep())
                .from(arrangeFlowersStep()).on("*").to(deliveryFlow())
                .end()
                .build();
    }

    @Bean
    public Step thankCustomerStep() {
        return new StepBuilder("thankCustomerStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Thanking the customer.");
                        return RepeatStatus.FINISHED;
                    }
                }, manager)
                .build();
    }

    @Bean
    public Step refundStep() {
        return new StepBuilder("refundStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Refunding customer money.");
                        return RepeatStatus.FINISHED;
                    }
                }, manager).build();
    }

    @Bean
    public Step leaveAtDoorStep() {
        return new StepBuilder("leaveAtDoorStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Leaving the package at the door.");
                        return RepeatStatus.FINISHED;
                    }
                }, manager)
                .build();
    }

    @Bean
    public Step storePackageStep() {
        return new StepBuilder("storePackageStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Storing the package while the customer address is located.");
                        return RepeatStatus.FINISHED;
                    }
                }, manager)
                .build();
    }

    @Bean
    public Step givePackageToCustomerStep() {
        return new StepBuilder("givePackageToCustomer", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        System.out.println("Given the package to the customer.");
                        return RepeatStatus.FINISHED;
                    }
                }, manager)
                .build();
    }

    @Bean
    public Step driveToAddressStep() {

        boolean GOT_LOST = false;
        return new StepBuilder("driveToAddressStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {

                        if (GOT_LOST) {
                            throw new RuntimeException("Got lost driving to the address");
                        }

                        System.out.println("Successfully arrived at the address.");
                        return RepeatStatus.FINISHED;
                    }
                }, manager)
                .build();
    }

    @Bean
    public Step packageItemStep() {
        return new StepBuilder("packageItemStep", jobRepository)
                .tasklet(new Tasklet() {

                    @Override
                    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
                        String item = chunkContext.getStepContext().getJobParameters().get("item").toString();
                        String date = chunkContext.getStepContext().getJobParameters().get("run.date").toString();

                        System.out.println(String.format("The %s has been packaged on %s.", item, date));
                        return RepeatStatus.FINISHED;
                    }
                }, manager)
                .build();
    }

    @Bean
    public Job deliverPackageJob() {
        return new JobBuilder("deliverPackageJob", jobRepository)
                .start(packageItemStep())
                .split(new SimpleAsyncTaskExecutor())
                .add(deliveryFlow(), billingFlow())
                .end()
                .build();
    }


    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(LinkedinBatchApplication.class, args);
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
