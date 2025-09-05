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
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.mapping.DefaultLineMapper;
import org.springframework.batch.item.file.transform.DelimitedLineTokenizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootApplication
public class LinkedinBatchApplication {

    public static final String[] TOKENS = new String[]{"order_id", "first_name", "last_name", "email", "cost", "item_id", "item_name", "ship_date"};

    @Autowired
    public JobRepository jobRepository;

    @Autowired
    public PlatformTransactionManager manager;

    @Bean
    public ItemReader<Order> itemReader() {
        FlatFileItemReader<Order> itemReader = new FlatFileItemReader<Order>();
        itemReader.setLinesToSkip(1);
//        itemReader.setResource(new FileSystemResource("src/main/resources/data/shipped_orders.csv"));
		itemReader.setResource(new ClassPathResource("/data/shipped_orders.csv"));

        DelimitedLineTokenizer tokenizer = new DelimitedLineTokenizer();
        tokenizer.setNames(TOKENS);

        DefaultLineMapper<Order> lineMapper = new DefaultLineMapper<Order>();
        lineMapper.setLineTokenizer(tokenizer);
        lineMapper.setFieldSetMapper(new OrderFieldSetMapper());
        itemReader.setLineMapper(lineMapper);
        return itemReader;

    }

    @Bean
    public Step chunkBasedStep() {
        return new StepBuilder("chunkBasedStep", jobRepository)
                .<Order, Order>chunk(100, manager)
                .reader(itemReader())
                .writer(getWriter()).build();
    }

    @Bean
    public ItemWriter<Order> getWriter() {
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
