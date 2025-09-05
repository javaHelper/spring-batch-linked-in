package com.linkedin.batch;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.database.PagingQueryProvider;
import org.springframework.batch.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.transform.BeanWrapperFieldExtractor;
import org.springframework.batch.item.file.transform.DelimitedLineAggregator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.io.File;
import java.io.IOException;

@SpringBootApplication
public class LinkedinBatchApplication {

    public static String[] names = new String[]{"orderId", "firstName", "lastName", "email", "cost", "itemId",
            "itemName", "shipDate"};

    public static String ORDER_SQL = "select order_id, first_name, last_name, email, cost, item_id, item_name, ship_date "
            + "from orders order by order_id";

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    public PlatformTransactionManager manager;

    @Autowired
    public DataSource dataSource;

    @Bean
    public ItemWriter<Order> itemWriter() throws IOException {
        String orderOutputPath = File.createTempFile("customerOutput", ".out").getAbsolutePath();
        System.out.println(">> Output Path = " + orderOutputPath);

        FlatFileItemWriter<Order> itemWriter = new FlatFileItemWriter<Order>();

        itemWriter.setResource(new FileSystemResource(orderOutputPath));
//        itemWriter.setResource(new ClassPathResource("/data/shipped_orders_output.csv"));

        DelimitedLineAggregator<Order> aggregator = new DelimitedLineAggregator<Order>();
        aggregator.setDelimiter(",");

        BeanWrapperFieldExtractor<Order> fieldExtractor = new BeanWrapperFieldExtractor<Order>();
        fieldExtractor.setNames(names);
        aggregator.setFieldExtractor(fieldExtractor);

        itemWriter.setLineAggregator(aggregator);
        return itemWriter;
    }

    @Bean
    public PagingQueryProvider queryProvider() throws Exception {
        SqlPagingQueryProviderFactoryBean factory = new SqlPagingQueryProviderFactoryBean();

        factory.setSelectClause("select order_id, first_name, last_name, email, cost, item_id, item_name, ship_date");
        factory.setFromClause("from orders");
        factory.setSortKey("order_id");
        factory.setDataSource(dataSource);
        return factory.getObject();
    }

    @Bean
    public ItemReader<Order> itemReader() throws Exception {
        return new JdbcPagingItemReaderBuilder<Order>()
                .dataSource(dataSource)
                .name("jdbcCursorItemReader")
                .queryProvider(queryProvider())
                .rowMapper(new OrderRowMapper())
                .pageSize(10)
                .build();

    }

    @Bean
    public Step chunkBasedStep() throws Exception {
        return new StepBuilder("chunkBasedStep", jobRepository)
                .<Order, Order>chunk(10, manager)
                .reader(itemReader())
                .writer(itemWriter())
                .build();
    }

    @Bean
    public Job job() throws Exception {
        return new JobBuilder("job", jobRepository)
                .incrementer(new RunIdIncrementer())
                .start(chunkBasedStep()).build();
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
