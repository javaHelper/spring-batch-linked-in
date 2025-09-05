package com.linkedin.batch;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.ItemWriter;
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
    public PlatformTransactionManager manager;

    @Bean
    public ItemReader<String> itemReader() {
        return new SimpleItemReader();
    }

    @Bean
    public Step chunkBasedStep() {
        return new StepBuilder("chunkBasedStep", jobRepository)
                .<String, String>chunk(3, manager)
                .reader(itemReader())
                .writer(getWriter())
                .build();
    }

    private ItemWriter<String> getWriter() {
        return items -> {
            System.out.println(String.format("Received list of size: %s", items.size()));
            items.forEach(System.out::println);
        };
    }


    @Bean
    public Job job() {
        return new JobBuilder("job", jobRepository)
                .start(chunkBasedStep())
                .build();
    }

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(LinkedinBatchApplication.class, args);
        JobLauncher jobLauncher = context.getBean(JobLauncher.class);
        Job deliverPackageJob = context.getBean("job", Job.class);

        try {
            JobExecution jobExecution = jobLauncher.run(deliverPackageJob, new JobParameters());
            System.out.println("STATUS :" + jobExecution.getStatus());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

}
